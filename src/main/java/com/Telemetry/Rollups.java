package com.Telemetry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Rollup and pruning SQL (telemetry design, "Tables and retention"). All times are UTC.
 * Rollups count human, non-owner traffic only; bot views are kept as a separate count.
 */
public final class Rollups {
    public static final long HOUR_MS = 3_600_000L;
    public static final long DAY_MS = 24 * HOUR_MS;
    /** A new session starts after 30 minutes without a page view from the same visitor_hash. */
    public static final long SESSION_GAP_MS = 30 * 60_000L;
    public static final int RAW_RETENTION_DAYS = 90;

    static final String HUMAN = "is_bot = 0 AND is_owner = 0";

    /**
     * Session CTEs over human page views in [?1, ?2): h (views), s (views with session id),
     * sess (one row per session: visitor_hash, start, n views, entry and exit path).
     */
    public static final String SESSIONS_CTE = """
        h AS (SELECT visitor_hash, ts, path FROM pageviews WHERE ts >= ?1 AND ts < ?2 AND %s),
        g AS (SELECT visitor_hash, ts, path,
                CASE WHEN ts - LAG(ts) OVER (PARTITION BY visitor_hash ORDER BY ts) <= %d THEN 0 ELSE 1 END AS starts
              FROM h),
        s AS (SELECT visitor_hash, ts, path,
                SUM(starts) OVER (PARTITION BY visitor_hash ORDER BY ts ROWS UNBOUNDED PRECEDING) AS sid
              FROM g),
        e AS (SELECT visitor_hash, sid, ts, path,
                FIRST_VALUE(path) OVER (PARTITION BY visitor_hash, sid ORDER BY ts) AS entry,
                FIRST_VALUE(path) OVER (PARTITION BY visitor_hash, sid ORDER BY ts DESC) AS exit_path
              FROM s),
        sess AS (SELECT visitor_hash, sid, MIN(ts) AS start, COUNT(*) AS n, MAX(entry) AS entry, MAX(exit_path) AS exit_path
                 FROM e GROUP BY visitor_hash, sid)
        """.formatted(HUMAN, SESSION_GAP_MS);

    private Rollups() { }

    public static long hourStart(long ms) {
        return Math.floorDiv(ms, HOUR_MS) * HOUR_MS;
    }

    public static long dayStart(LocalDate day) {
        return day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    public static LocalDate dayOf(long ms) {
        return Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate();
    }

    /** Re-aggregates one hour into rollup_hourly_traffic (idempotent). */
    public static void rollupHour(Connection c, long hourStart) throws SQLException {
        try (PreparedStatement del = c.prepareStatement("DELETE FROM rollup_hourly_traffic WHERE hour = ?")) {
            del.setLong(1, hourStart);
            del.executeUpdate();
        }
        String sql = """
            INSERT INTO rollup_hourly_traffic (hour, path, country, referrer_domain, device_class, views, visitors)
            SELECT ?, path, COALESCE(country, ''), COALESCE(referrer_domain, ''), COALESCE(device_class, ''),
                   COUNT(*), COUNT(DISTINCT visitor_hash)
            FROM pageviews WHERE ts >= ? AND ts < ? AND %s
            GROUP BY 2, 3, 4, 5
            """.formatted(HUMAN);
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, hourStart);
            ps.setLong(2, hourStart);
            ps.setLong(3, hourStart + HOUR_MS);
            ps.executeUpdate();
        }
    }

    /**
     * Recomputes one day's row in rollup_daily_visitors from raw page views in
     * [day start, min(day end, upTo)). Sessions belong to the day they start in.
     */
    public static void rollupDay(Connection c, LocalDate day, long upTo) throws SQLException {
        long from = dayStart(day);
        long to = Math.min(from + DAY_MS, upTo);
        String sql = "INSERT OR REPLACE INTO rollup_daily_visitors "
            + "(day, views, visitors, sessions, bounces, bounce_rate, bot_views) WITH "
            + SESSIONS_CTE
            + """
            SELECT ?3,
                (SELECT COUNT(*) FROM h),
                (SELECT COUNT(DISTINCT visitor_hash) FROM h),
                (SELECT COUNT(*) FROM sess),
                (SELECT COALESCE(SUM(n = 1), 0) FROM sess),
                (SELECT COALESCE(AVG(n = 1), 0.0) FROM sess),
                (SELECT COUNT(*) FROM pageviews WHERE ts >= ?1 AND ts < ?2 AND is_bot = 1 AND is_owner = 0)
            """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, from);
            ps.setLong(2, to);
            ps.setString(3, day.toString());
            ps.executeUpdate();
        }
    }

    /**
     * Element stats over human interactions in [?1, ?2), grouped by the given columns of
     * path, name, item_id ('' when none) and day. Optional filters: ?3 path, ?4 name, ?5 item
     * id (bind null for none). Columns: the group columns, then impressions, clicks, unique
     * viewers, unique clickers and the median visible ms of impressions.
     */
    public static String elementStatsSql(String groupColumns, boolean topLevelOnly) {
        return """
            WITH i AS (SELECT path, name, COALESCE(item_id, '') AS item_id, date(ts / 1000, 'unixepoch') AS day,
                              kind, visible_ms, visitor_hash
                       FROM interactions WHERE ts >= ?1 AND ts < ?2 AND %s
                         AND (?3 IS NULL OR path = ?3) AND (?4 IS NULL OR name = ?4)
                         AND (?5 IS NULL OR COALESCE(item_id, '') = ?5) %s),
            m AS (SELECT %s, visible_ms,
                    ROW_NUMBER() OVER (PARTITION BY %s ORDER BY visible_ms) AS rn,
                    COUNT(*) OVER (PARTITION BY %s) AS cnt
                  FROM i WHERE kind = 'impression' AND visible_ms IS NOT NULL),
            med AS (SELECT %s, AVG(visible_ms) AS median_visible_ms
                    FROM m WHERE rn IN ((cnt + 1) / 2, (cnt + 2) / 2) GROUP BY %s)
            SELECT %s, SUM(kind = 'impression'), SUM(kind = 'click'),
                   COUNT(DISTINCT CASE WHEN kind = 'impression' THEN visitor_hash END),
                   COUNT(DISTINCT CASE WHEN kind = 'click' THEN visitor_hash END),
                   MAX(median_visible_ms)
            FROM i LEFT JOIN med USING (%s)
            GROUP BY %s
            """.formatted(HUMAN, topLevelOnly ? "AND parents IS NULL" : "",
                groupColumns, groupColumns, groupColumns, groupColumns, groupColumns,
                groupColumns, groupColumns, groupColumns);
    }

    /** Recomputes one day's rows in rollup_daily_elements from raw interactions in [day start, min(day end, upTo)). */
    public static void rollupDayElements(Connection c, LocalDate day, long upTo) throws SQLException {
        long from = dayStart(day);
        long to = Math.min(from + DAY_MS, upTo);
        try (PreparedStatement del = c.prepareStatement("DELETE FROM rollup_daily_elements WHERE day = ?")) {
            del.setString(1, day.toString());
            del.executeUpdate();
        }
        String sql = "INSERT INTO rollup_daily_elements (path, name, item_id, impressions, clicks, viewers, clickers,"
            + " median_visible_ms, day) SELECT *, ?6 FROM (" + elementStatsSql("path, name, item_id", false) + ")";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, from);
            ps.setLong(2, to);
            ps.setNull(3, java.sql.Types.VARCHAR);
            ps.setNull(4, java.sql.Types.VARCHAR);
            ps.setNull(5, java.sql.Types.VARCHAR);
            ps.setString(6, day.toString());
            ps.executeUpdate();
        }
    }

    /** Deletes raw rows older than the retention window. Returns rows deleted. */
    public static int pruneRaw(Connection c, long now) throws SQLException {
        long cutoff = now - RAW_RETENTION_DAYS * DAY_MS;
        int total = 0;
        for (String table : new String[] {"pageviews", "custom_events", "interactions", "security_events"}) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE ts < ?")) {
                ps.setLong(1, cutoff);
                total += ps.executeUpdate();
            }
        }
        return total;
    }

    public static Long readMetaLong(Connection c, String key) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT value FROM telemetry_meta WHERE key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Long.valueOf(rs.getString(1)) : null;
            }
        }
    }

    public static void writeMeta(Connection c, String key, String value) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT OR REPLACE INTO telemetry_meta (key, value) VALUES (?, ?)")) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }
}
