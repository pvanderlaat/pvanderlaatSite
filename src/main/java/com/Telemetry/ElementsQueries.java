package com.Telemetry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The admin Elements tab for any UTC date range, optionally filtered to one page (path):
 * every data-log element with impressions, clicks, click-through rate, unique viewers and
 * median visible time; a drill-down into one element's item ids and into one item's days;
 * and a section scroll-depth view for the page.
 *
 * Like the Visitors tab, days still in raw retention (the last 90) come from interactions and
 * older days from rollup_daily_elements. Across that boundary, unique viewers and clickers are
 * added up and the median visible time is the impression-weighted mean of daily medians, so
 * both are approximate for ranges that reach past 90 days.
 *
 * Sections are top-level tracked elements: those with no tracked parent. Their reach is the
 * share of the page's views in which they got an impression (an impression counts once per
 * element per page view). It comes from raw rows only, which record parents.
 */
public final class ElementsQueries {
    static final int LIMIT = 100;

    private ElementsQueries() { }

    record Filter(String path, String name, String itemId) { }

    private static final class Stats {
        long impressions, clicks, viewers, clickers;
        double weightedMedian; // sum of median * impressions-with-median
        long medianWeight;

        void add(long imp, long clk, long view, long click, Double median, long medianImpressions) {
            impressions += imp;
            clicks += clk;
            viewers += view;
            clickers += click;
            if (median != null && medianImpressions > 0) {
                weightedMedian += median * medianImpressions;
                medianWeight += medianImpressions;
            }
        }

        Map<String, Object> toRow(String key, String value) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put(key, value);
            r.put("impressions", impressions);
            r.put("clicks", clicks);
            r.put("ctr", impressions == 0 ? null : (double) clicks / impressions);
            r.put("viewers", viewers);
            r.put("clickers", clickers);
            r.put("medianVisibleMs", medianWeight == 0 ? null : Math.round(weightedMedian / medianWeight));
            return r;
        }
    }

    public static Map<String, Object> elements(Connection c, LocalDate fromDay, LocalDate toDay, String path,
                                               String name, String itemId, long now) throws SQLException {
        LocalDate today = Rollups.dayOf(now);
        LocalDate rawStartDay = today.minusDays(Rollups.RAW_RETENTION_DAYS - 1);
        long rawFrom = Rollups.dayStart(fromDay.isBefore(rawStartDay) ? rawStartDay : fromDay);
        long rawTo = Math.min(Rollups.dayStart(toDay.plusDays(1)), now + 1);
        boolean hasRaw = rawFrom < rawTo;
        LocalDate rollupTo = toDay.isBefore(rawStartDay) ? toDay : rawStartDay.minusDays(1);
        boolean hasRollup = !fromDay.isAfter(rollupTo);
        Range range = new Range(hasRaw, rawFrom, rawTo, hasRollup, fromDay, rollupTo);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDay.toString());
        out.put("to", toDay.toString());
        out.put("rawFrom", Rollups.dayOf(rawFrom).toString());
        out.put("path", path);
        out.put("name", name);
        out.put("itemId", itemId);
        out.put("paths", paths(c, range));
        out.put("elements", rows(c, range, "name", new Filter(path, null, null)));
        if (name != null) {
            out.put("items", rows(c, range, "item_id", new Filter(path, name, null)));
        }
        if (name != null && itemId != null) {
            out.put("days", days(c, range, new Filter(path, name, itemId), fromDay, toDay));
        }
        if (path != null) {
            out.put("sections", hasRaw ? sections(c, path, rawFrom, rawTo) : List.of());
        }
        return out;
    }

    record Range(boolean hasRaw, long rawFrom, long rawTo, boolean hasRollup, LocalDate rollupFrom, LocalDate rollupTo) { }

    /** Stats grouped by one column (name, item_id or day), raw and rollup parts combined. */
    private static Map<String, Stats> grouped(Connection c, Range range, String column, Filter f) throws SQLException {
        Map<String, Stats> stats = new HashMap<>();
        if (range.hasRaw()) {
            try (PreparedStatement ps = c.prepareStatement(Rollups.elementStatsSql(column, false))) {
                ps.setLong(1, range.rawFrom());
                ps.setLong(2, range.rawTo());
                bindFilter(ps, f, 3);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        double median = rs.getDouble(6);
                        Double m = rs.wasNull() ? null : median;
                        stats.computeIfAbsent(rs.getString(1), k -> new Stats())
                            .add(rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5), m, rs.getLong(2));
                    }
                }
            }
        }
        if (range.hasRollup()) {
            String sql = "SELECT " + column + ", SUM(impressions), SUM(clicks), SUM(viewers), SUM(clickers),"
                + " SUM(median_visible_ms * impressions) / NULLIF(SUM(CASE WHEN median_visible_ms IS NOT NULL THEN impressions END), 0),"
                + " SUM(CASE WHEN median_visible_ms IS NOT NULL THEN impressions ELSE 0 END)"
                + " FROM rollup_daily_elements WHERE day >= ?1 AND day <= ?2"
                + " AND (?3 IS NULL OR path = ?3) AND (?4 IS NULL OR name = ?4) AND (?5 IS NULL OR item_id = ?5)"
                + " GROUP BY 1";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, range.rollupFrom().toString());
                ps.setString(2, range.rollupTo().toString());
                bindFilter(ps, f, 3);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        double median = rs.getDouble(6);
                        Double m = rs.wasNull() ? null : median;
                        stats.computeIfAbsent(rs.getString(1), k -> new Stats())
                            .add(rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5), m, rs.getLong(7));
                    }
                }
            }
        }
        return stats;
    }

    private static void bindFilter(PreparedStatement ps, Filter f, int first) throws SQLException {
        String[] values = {f.path(), f.name(), f.itemId()};
        for (int i = 0; i < values.length; i++) {
            if (values[i] == null) ps.setNull(first + i, Types.VARCHAR);
            else ps.setString(first + i, values[i]);
        }
    }

    private static List<Map<String, Object>> rows(Connection c, Range range, String column, Filter f) throws SQLException {
        String key = column.equals("item_id") ? "itemId" : column;
        List<Map<String, Object>> out = new ArrayList<>();
        grouped(c, range, column, f).entrySet().stream()
            .sorted(Comparator.comparingLong((Map.Entry<String, Stats> e) -> -e.getValue().impressions)
                .thenComparingLong(e -> -e.getValue().clicks)
                .thenComparing(Map.Entry::getKey))
            .limit(LIMIT)
            .forEach(e -> out.add(e.getValue().toRow(key, e.getKey())));
        return out;
    }

    /** One item's impressions and clicks per day over the whole range, zero-filled. */
    private static List<Map<String, Object>> days(Connection c, Range range, Filter f, LocalDate from, LocalDate to) throws SQLException {
        Map<String, Stats> byDay = grouped(c, range, "day", f);
        List<Map<String, Object>> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            out.add(byDay.getOrDefault(d.toString(), new Stats()).toRow("day", d.toString()));
        }
        return out;
    }

    /** Every path with element data in the range, for the page filter. */
    private static List<String> paths(Connection c, Range range) throws SQLException {
        TreeSet<String> paths = new TreeSet<>();
        if (range.hasRaw()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT DISTINCT path FROM interactions WHERE ts >= ? AND ts < ? AND " + Rollups.HUMAN)) {
                ps.setLong(1, range.rawFrom());
                ps.setLong(2, range.rawTo());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) paths.add(rs.getString(1));
                }
            }
        }
        if (range.hasRollup()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT DISTINCT path FROM rollup_daily_elements WHERE day >= ? AND day <= ?")) {
                ps.setString(1, range.rollupFrom().toString());
                ps.setString(2, range.rollupTo().toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) paths.add(rs.getString(1));
                }
            }
        }
        return new ArrayList<>(paths);
    }

    /** Scroll depth: each top-level element's reach, as impressions per page view of the path. */
    private static List<Map<String, Object>> sections(Connection c, String path, long from, long to) throws SQLException {
        long pageViews;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM pageviews WHERE ts >= ? AND ts < ? AND path = ? AND " + Rollups.HUMAN)) {
            ps.setLong(1, from);
            ps.setLong(2, to);
            ps.setString(3, path);
            try (ResultSet rs = ps.executeQuery()) {
                pageViews = rs.next() ? rs.getLong(1) : 0;
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(Rollups.elementStatsSql("name", true) + " ORDER BY 2 DESC, 1")) {
            ps.setLong(1, from);
            ps.setLong(2, to);
            bindFilter(ps, new Filter(path, null, null), 3);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long impressions = rs.getLong(2);
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("name", rs.getString(1));
                    r.put("impressions", impressions);
                    r.put("pageViews", pageViews);
                    r.put("reach", pageViews == 0 ? null : Math.min(1.0, (double) impressions / pageViews));
                    out.add(r);
                }
            }
        }
        return out;
    }
}
