package com.Telemetry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The admin Visitors tab for any UTC date range. Days still in raw retention (the last 90)
 * are read from raw tables, so a visit shows up within seconds; older days come from the
 * rollups, which carry views (and daily visitors, sessions and bounces) but no cities,
 * browsers, entry/exit pages, custom events or hashes.
 */
public final class VisitorsQueries {
    static final int LIMIT = 50;
    static final int IP_HASH_LIMIT = 20;

    private VisitorsQueries() { }

    public static Map<String, Object> visitors(Connection c, LocalDate fromDay, LocalDate toDay, long now) throws SQLException {
        LocalDate today = Rollups.dayOf(now);
        LocalDate rawStartDay = today.minusDays(Rollups.RAW_RETENTION_DAYS - 1);
        long rawFrom = Rollups.dayStart(fromDay.isBefore(rawStartDay) ? rawStartDay : fromDay);
        long rawTo = Math.min(Rollups.dayStart(toDay.plusDays(1)), now + 1);
        boolean hasRaw = rawFrom < rawTo;
        LocalDate rollupTo = toDay.isBefore(rawStartDay) ? toDay : rawStartDay.minusDays(1);
        boolean hasRollup = !fromDay.isAfter(rollupTo);

        // Per-day series.
        Map<String, long[]> days = new HashMap<>(); // views, visitors, sessions, bounces, botViews
        if (hasRollup) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT day, views, visitors, sessions, bounces, bot_views FROM rollup_daily_visitors WHERE day >= ? AND day <= ?")) {
                ps.setString(1, fromDay.toString());
                ps.setString(2, rollupTo.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        days.put(rs.getString(1), new long[] {rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5), rs.getLong(6)});
                    }
                }
            }
        }
        long rawVisitors = 0;
        long ownerViews = 0;
        if (hasRaw) {
            forEachRow(c, "SELECT date(ts / 1000, 'unixepoch'), COUNT(*), COUNT(DISTINCT visitor_hash) FROM pageviews"
                    + " WHERE ts >= ?1 AND ts < ?2 AND " + Rollups.HUMAN + " GROUP BY 1", rawFrom, rawTo,
                rs -> { long[] d = days.computeIfAbsent(rs.getString(1), k -> new long[5]); d[0] = rs.getLong(2); d[1] = rs.getLong(3); });
            forEachRow(c, "WITH " + Rollups.SESSIONS_CTE
                    + " SELECT date(start / 1000, 'unixepoch'), COUNT(*), SUM(n = 1) FROM sess GROUP BY 1", rawFrom, rawTo,
                rs -> { long[] d = days.computeIfAbsent(rs.getString(1), k -> new long[5]); d[2] = rs.getLong(2); d[3] = rs.getLong(3); });
            forEachRow(c, "SELECT date(ts / 1000, 'unixepoch'), COUNT(*) FROM pageviews"
                    + " WHERE ts >= ?1 AND ts < ?2 AND is_bot = 1 AND is_owner = 0 GROUP BY 1", rawFrom, rawTo,
                rs -> { long[] d = days.computeIfAbsent(rs.getString(1), k -> new long[5]); d[4] = rs.getLong(2); });
            rawVisitors = scalar(c, "SELECT COUNT(DISTINCT visitor_hash) FROM pageviews WHERE ts >= ?1 AND ts < ?2 AND "
                + Rollups.HUMAN, rawFrom, rawTo);
            ownerViews = scalar(c, "SELECT COUNT(*) FROM pageviews WHERE ts >= ?1 AND ts < ?2 AND is_owner = 1", rawFrom, rawTo);
        }

        List<Map<String, Object>> series = new ArrayList<>();
        long views = 0, sessions = 0, bounces = 0, botViews = 0, rollupVisitors = 0;
        for (LocalDate d = fromDay; !d.isAfter(toDay); d = d.plusDays(1)) {
            long[] v = days.getOrDefault(d.toString(), new long[5]);
            views += v[0];
            sessions += v[2];
            bounces += v[3];
            botViews += v[4];
            if (!d.isAfter(rollupTo)) rollupVisitors += v[1];
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("day", d.toString());
            row.put("views", v[0]);
            row.put("visitors", v[1]);
            row.put("sessions", v[2]);
            row.put("bounces", v[3]);
            row.put("botViews", v[4]);
            series.add(row);
        }

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("views", views);
        // Distinct over the raw part; older days can only add their daily counts.
        totals.put("visitors", rawVisitors + rollupVisitors);
        totals.put("sessions", sessions);
        totals.put("bounceRate", sessions == 0 ? 0.0 : (double) bounces / sessions);
        totals.put("botViews", botViews);
        totals.put("botShare", views + botViews == 0 ? 0.0 : (double) botViews / (views + botViews));
        totals.put("ownerViews", ownerViews);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDay.toString());
        out.put("to", toDay.toString());
        out.put("rawFrom", Rollups.dayOf(rawFrom).toString());
        out.put("totals", totals);
        out.put("days", series);

        long rollupFromMs = Rollups.dayStart(fromDay);
        long rollupToMs = hasRollup ? Rollups.dayStart(rollupTo.plusDays(1)) : rollupFromMs;
        out.put("pages", breakdown(c, "path", "(other)", hasRaw, rawFrom, rawTo, hasRollup, rollupFromMs, rollupToMs));
        out.put("referrers", breakdown(c, "referrer_domain", "(direct)", hasRaw, rawFrom, rawTo, hasRollup, rollupFromMs, rollupToMs));
        out.put("countries", breakdown(c, "country", "(unknown)", hasRaw, rawFrom, rawTo, hasRollup, rollupFromMs, rollupToMs));
        out.put("devices", breakdown(c, "device_class", "(unknown)", hasRaw, rawFrom, rawTo, hasRollup, rollupFromMs, rollupToMs));
        out.put("cities", breakdown(c, "city", "(unknown)", hasRaw, rawFrom, rawTo, false, 0, 0));
        out.put("browsers", breakdown(c, "browser", "(unknown)", hasRaw, rawFrom, rawTo, false, 0, 0));
        out.put("operatingSystems", breakdown(c, "os", "(unknown)", hasRaw, rawFrom, rawTo, false, 0, 0));
        out.put("entryPages", hasRaw ? sessionPages(c, "entry", rawFrom, rawTo) : List.of());
        out.put("exitPages", hasRaw ? sessionPages(c, "exit_path", rawFrom, rawTo) : List.of());
        out.put("customEvents", hasRaw ? customEvents(c, rawFrom, rawTo) : List.of());
        out.put("ipHashes", hasRaw ? ipHashes(c, rawFrom, rawTo) : List.of());
        return out;
    }

    @FunctionalInterface
    interface RowHandler {
        void handle(ResultSet rs) throws SQLException;
    }

    private static void forEachRow(Connection c, String sql, long from, long to, RowHandler h) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, from);
            ps.setLong(2, to);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) h.handle(rs);
            }
        }
    }

    private static long scalar(Connection c, String sql, long from, long to) throws SQLException {
        long[] v = new long[1];
        forEachRow(c, sql, from, to, rs -> v[0] = rs.getLong(1));
        return v[0];
    }

    /** Views and visitors per value from raw rows, plus views from rollups for older days. */
    private static List<Map<String, Object>> breakdown(Connection c, String column, String emptyLabel,
            boolean hasRaw, long rawFrom, long rawTo, boolean hasRollup, long rollupFrom, long rollupTo) throws SQLException {
        Map<String, long[]> rows = new HashMap<>();
        if (hasRaw) {
            forEachRow(c, "SELECT COALESCE(" + column + ", ''), COUNT(*), COUNT(DISTINCT visitor_hash) FROM pageviews"
                    + " WHERE ts >= ?1 AND ts < ?2 AND " + Rollups.HUMAN + " GROUP BY 1", rawFrom, rawTo,
                rs -> rows.put(rs.getString(1), new long[] {rs.getLong(2), rs.getLong(3)}));
        }
        if (hasRollup) {
            forEachRow(c, "SELECT " + column + ", SUM(views) FROM rollup_hourly_traffic WHERE hour >= ?1 AND hour < ?2 GROUP BY 1",
                rollupFrom, rollupTo, rs -> rows.computeIfAbsent(rs.getString(1), k -> new long[2])[0] += rs.getLong(2));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        rows.entrySet().stream()
            .sorted(Comparator.comparingLong((Map.Entry<String, long[]> e) -> -e.getValue()[0]).thenComparing(Map.Entry::getKey))
            .limit(LIMIT)
            .forEach(e -> {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("name", e.getKey().isEmpty() ? emptyLabel : e.getKey());
                r.put("views", e.getValue()[0]);
                r.put("visitors", e.getValue()[1]);
                out.add(r);
            });
        return out;
    }

    private static List<Map<String, Object>> sessionPages(Connection c, String column, long from, long to) throws SQLException {
        List<Map<String, Object>> out = new ArrayList<>();
        forEachRow(c, "WITH " + Rollups.SESSIONS_CTE + " SELECT " + column + ", COUNT(*), SUM(n = 1) FROM sess"
                + " GROUP BY 1 ORDER BY 2 DESC, 1 LIMIT " + LIMIT, from, to,
            rs -> {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("name", rs.getString(1));
                r.put("sessions", rs.getLong(2));
                r.put("bounces", rs.getLong(3));
                out.add(r);
            });
        return out;
    }

    private static List<Map<String, Object>> customEvents(Connection c, long from, long to) throws SQLException {
        List<Map<String, Object>> out = new ArrayList<>();
        forEachRow(c, "SELECT name, COUNT(*), COUNT(DISTINCT visitor_hash) FROM custom_events"
                + " WHERE ts >= ?1 AND ts < ?2 AND " + Rollups.HUMAN + " GROUP BY 1 ORDER BY 2 DESC, 1 LIMIT " + LIMIT, from, to,
            rs -> {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("name", rs.getString(1));
                r.put("count", rs.getLong(2));
                r.put("visitors", rs.getLong(3));
                out.add(r);
            });
        return out;
    }

    /** Each ip_hash's share of all non-owner page views in the range, bots included. */
    private static List<Map<String, Object>> ipHashes(Connection c, long from, long to) throws SQLException {
        long total = scalar(c, "SELECT COUNT(*) FROM pageviews WHERE ts >= ?1 AND ts < ?2 AND is_owner = 0", from, to);
        List<Map<String, Object>> out = new ArrayList<>();
        forEachRow(c, "SELECT ip_hash, COUNT(*), COUNT(DISTINCT visitor_hash), SUM(is_bot), MAX(net_hash) FROM pageviews"
                + " WHERE ts >= ?1 AND ts < ?2 AND is_owner = 0 GROUP BY 1 ORDER BY 2 DESC, 1 LIMIT " + IP_HASH_LIMIT, from, to,
            rs -> {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("ipHash", rs.getString(1));
                r.put("netHash", rs.getString(5));
                r.put("views", rs.getLong(2));
                r.put("share", total == 0 ? 0.0 : (double) rs.getLong(2) / total);
                r.put("visitors", rs.getLong(3));
                r.put("botViews", rs.getLong(4));
                out.add(r);
            });
        return out;
    }
}
