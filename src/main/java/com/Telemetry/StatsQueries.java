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
 * The public /stats summary: last 30 days (UTC), from rollup tables only. The one exception
 * is the privacy threshold: a row with fewer than 3 unique visitors is merged into "Other",
 * and unique visitors over 30 days can't be summed from hourly rows, so that check counts
 * distinct visitor_hash values in raw page views (kept 90 days, longer than the window).
 */
public final class StatsQueries {
    public static final int DAYS = 30;
    public static final int MIN_VISITORS = 3;
    public static final int TOP_N = 10;
    public static final String OTHER = "Other";

    private StatsQueries() { }

    public static Map<String, Object> summary(Connection c, long now) throws SQLException {
        LocalDate today = Rollups.dayOf(now);
        LocalDate fromDay = today.minusDays(DAYS - 1);
        long fromMs = Rollups.dayStart(fromDay);
        Long lastHour = Rollups.readMetaLong(c, RollupJobs.LAST_HOUR_KEY);
        long toMs = lastHour == null ? fromMs : Math.max(fromMs, lastHour + Rollups.HOUR_MS);

        Map<String, long[]> byDay = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT day, views, visitors FROM rollup_daily_visitors WHERE day >= ? AND day <= ?")) {
            ps.setString(1, fromDay.toString());
            ps.setString(2, today.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) byDay.put(rs.getString(1), new long[] {rs.getLong(2), rs.getLong(3)});
            }
        }
        List<Map<String, Object>> days = new ArrayList<>();
        long totalViews = 0;
        for (LocalDate d = fromDay; !d.isAfter(today); d = d.plusDays(1)) {
            long[] v = byDay.getOrDefault(d.toString(), new long[2]);
            totalViews += v[0];
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("day", d.toString());
            row.put("views", v[0]);
            row.put("visitors", v[1]);
            days.add(row);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDay.toString());
        out.put("to", today.toString());
        out.put("updatedThrough", toMs);
        out.put("totalViews", totalViews);
        out.put("days", days);
        out.put("pages", breakdown(c, "path", "(other)", fromMs, toMs));
        out.put("referrers", breakdown(c, "referrer_domain", "(direct)", fromMs, toMs));
        out.put("countries", breakdown(c, "country", "(unknown)", fromMs, toMs));
        out.put("devices", breakdown(c, "device_class", "(unknown)", fromMs, toMs));
        return out;
    }

    /**
     * Views per value of a rollup column, top 10, with values seen by fewer than 3 unique
     * visitors (and everything past the top 10) merged into "Other".
     */
    static List<Map<String, Object>> breakdown(Connection c, String column, String emptyLabel,
                                               long fromMs, long toMs) throws SQLException {
        Map<String, Long> views = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + column + ", SUM(views) FROM rollup_hourly_traffic WHERE hour >= ? AND hour < ? GROUP BY 1")) {
            ps.setLong(1, fromMs);
            ps.setLong(2, toMs);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) views.put(rs.getString(1), rs.getLong(2));
            }
        }
        Map<String, Long> visitors = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(" + column + ", ''), COUNT(DISTINCT visitor_hash) FROM pageviews"
                + " WHERE ts >= ? AND ts < ? AND " + Rollups.HUMAN + " GROUP BY 1")) {
            ps.setLong(1, fromMs);
            ps.setLong(2, toMs);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) visitors.put(rs.getString(1), rs.getLong(2));
            }
        }

        List<Map.Entry<String, Long>> safe = new ArrayList<>();
        long other = 0;
        for (Map.Entry<String, Long> e : views.entrySet()) {
            if (visitors.getOrDefault(e.getKey(), 0L) >= MIN_VISITORS) safe.add(e);
            else other += e.getValue();
        }
        safe.sort(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < safe.size(); i++) {
            Map.Entry<String, Long> e = safe.get(i);
            if (i >= TOP_N) {
                other += e.getValue();
                continue;
            }
            rows.add(row(e.getKey().isEmpty() ? emptyLabel : e.getKey(), e.getValue()));
        }
        if (other > 0) rows.add(row(OTHER, other));
        return rows;
    }

    private static Map<String, Object> row(String name, long views) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("name", name);
        r.put("views", views);
        return r;
    }
}
