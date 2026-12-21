package com.Telemetry;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.Telemetry.TestEvents.pv;
import static org.junit.jupiter.api.Assertions.*;

class RollupsTest {
    @TempDir Path tmp;
    private TelemetryStore store;
    private TelemetryService service;
    private TestClock clock;
    private RollupJobs jobs;

    @BeforeEach
    void setUp() {
        store = new TelemetryStore(tmp);
        service = new TelemetryService(store, 1000, false);
        clock = new TestClock("2026-12-13T12:30:00Z");
        jobs = new RollupJobs(store, new SaltService(store, clock), clock, null);
    }

    @AfterEach
    void close() {
        store.close();
    }

    private void seedDay() {
        // v1: two sessions (40-minute gap), the second a bounce. v2: one bounce. v3: two views, one session.
        service.record(pv("2026-12-13T10:00:00Z", "/", "v1"));
        service.record(pv("2026-12-13T10:10:00Z", "/projects", "v1"));
        service.record(pv("2026-12-13T10:50:00Z", "/resume", "v1"));
        service.record(pv("2026-12-13T10:20:00Z", "/", "v2"));
        service.record(pv("2026-12-13T11:05:00Z", "/projects", "v3"));
        service.record(pv("2026-12-13T11:06:00Z", "/projects/9", "v3"));
        service.record(pv("2026-12-13T10:30:00Z", "/", "bot", Map.of("is_bot", true)));
        service.record(pv("2026-12-13T10:40:00Z", "/", "me", Map.of("is_owner", true)));
        service.record(pv("2026-12-13T12:10:00Z", "/", "v4")); // current hour: not rolled up yet
        service.flushNow();
    }

    private List<String> rows(String sql) throws Exception {
        return store.read(c -> {
            List<String> out = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                int n = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i <= n; i++) sb.append(i > 1 ? "|" : "").append(rs.getString(i));
                    out.add(sb.toString());
                }
            }
            return out;
        });
    }

    @Test
    void rollsUpEachFinishedHourOfHumanNonOwnerTraffic() throws Exception {
        seedDay();
        assertEquals(2, jobs.rollupPendingHours(), "10:00 and 11:00; 12:00 isn't finished");
        long h10 = TestEvents.ms("2026-12-13T10:00:00Z");
        long h11 = TestEvents.ms("2026-12-13T11:00:00Z");
        assertEquals(List.of(
            h10 + "|/|US||desktop|2|2",
            h10 + "|/projects|US||desktop|1|1",
            h10 + "|/resume|US||desktop|1|1",
            h11 + "|/projects|US||desktop|1|1",
            h11 + "|/projects/9|US||desktop|1|1"),
            rows("SELECT hour, path, country, referrer_domain, device_class, views, visitors FROM rollup_hourly_traffic ORDER BY hour, path"));
    }

    @Test
    void dailyRollupDerivesSessionsAndBounces() throws Exception {
        seedDay();
        jobs.rollupPendingHours();
        // 6 human views, 3 visitors, 4 sessions (v1 twice), 2 bounces, 1 bot view; owner excluded.
        assertEquals(List.of("2026-12-13|6|3|4|2|0.5|1"),
            rows("SELECT day, views, visitors, sessions, bounces, bounce_rate, bot_views FROM rollup_daily_visitors"));
    }

    @Test
    void laterRunsOnlyDoNewHoursAndUpdateTheDay() throws Exception {
        seedDay();
        jobs.rollupPendingHours();
        assertEquals(0, jobs.rollupPendingHours());
        clock.set("2026-12-13T13:20:00Z");
        assertEquals(1, jobs.rollupPendingHours());
        assertEquals(List.of("2026-12-13|7|4|5"), rows("SELECT day, views, visitors, sessions FROM rollup_daily_visitors"));
    }

    @Test
    void waitsOutTheLateWindowBeforeRollingUpAnHour() throws Exception {
        seedDay();
        jobs.rollupPendingHours();                       // 12:30: up to 11:00
        clock.set("2026-12-13T13:15:59Z");
        assertEquals(0, jobs.rollupPendingHours(), "12:00 events may still arrive with a browser time until 13:15");
        // A page view at 12:58 by the browser's clock, delivered at 13:10.
        service.record(pv("2026-12-13T12:58:00Z", "/resume", "v8"));
        service.flushNow();
        clock.set("2026-12-13T13:20:00Z");
        assertEquals(1, jobs.rollupPendingHours());
        assertEquals(List.of("1"), rows("SELECT SUM(views) FROM rollup_hourly_traffic WHERE path = '/resume' AND hour = "
            + TestEvents.ms("2026-12-13T12:00:00Z")));
    }

    @Test
    void catchesUpHoursMissedWhileDown() throws Exception {
        seedDay();
        jobs.rollupPendingHours();
        service.record(pv("2026-12-14T02:15:00Z", "/stats", "v9"));
        service.flushNow();
        clock.set("2026-12-14T05:20:00Z");
        assertEquals(17, jobs.rollupPendingHours(), "12:00 on the 13th through 04:00 on the 14th");
        assertEquals(List.of("2026-12-13|7", "2026-12-14|1"), rows("SELECT day, views FROM rollup_daily_visitors ORDER BY day"));
    }

    @Test
    void pruneDeletesRawRowsOlderThan90DaysOnly() throws Exception {
        service.record(pv("2026-09-13T12:00:00Z", "/", "old"));  // 91 days before
        service.record(pv("2026-09-15T12:00:00Z", "/", "kept")); // 89 days before
        service.record(TestEvents.custom("2026-09-01T00:00:00Z", "resume_download", "old"));
        service.flushNow();
        assertEquals(Integer.valueOf(2), store.write(c -> Rollups.pruneRaw(c, clock.millis())));
        assertEquals(List.of("kept"), rows("SELECT visitor_hash FROM pageviews"));
    }

    @Test
    void nightlyJobPrunesAndRotatesSalts() throws Exception {
        service.record(pv("2026-08-01T12:00:00Z", "/", "old"));
        service.flushNow();
        jobs.nightly();
        assertEquals(List.of(), rows("SELECT id FROM pageviews"));
        assertEquals(List.of("2026-12"), rows("SELECT month FROM salts"));
    }

    // ---- public /stats ----

    @Test
    void statsSummaryMergesRowsWithFewerThan3VisitorsIntoOther() throws Exception {
        service.record(pv("2026-12-13T10:00:00Z", "/", "v1"));
        service.record(pv("2026-12-13T10:01:00Z", "/", "v2"));
        service.record(pv("2026-12-13T10:02:00Z", "/", "v3"));
        service.record(pv("2026-12-13T10:03:00Z", "/", "v3"));
        service.record(pv("2026-12-13T10:04:00Z", "/resume", "v1"));
        service.record(pv("2026-12-13T10:05:00Z", "/resume", "v1"));
        service.record(pv("2026-12-13T10:06:00Z", "/", "bot", Map.of("is_bot", true)));
        service.flushNow();
        jobs.rollupPendingHours();

        Map<String, Object> s = store.read(c -> StatsQueries.summary(c, clock.millis()));
        assertEquals("2026-11-14", s.get("from"));
        assertEquals("2026-12-13", s.get("to"));
        assertEquals(6L, s.get("totalViews"));
        assertEquals(30, ((List<?>) s.get("days")).size());
        assertEquals(List.of(Map.of("name", "/", "views", 4L), Map.of("name", "Other", "views", 2L)), s.get("pages"));
        assertEquals(List.of(Map.of("name", "US", "views", 6L)), s.get("countries"));
        assertEquals(List.of(Map.of("name", "(direct)", "views", 6L)), s.get("referrers"));
        String json = s.toString();
        assertFalse(json.contains("Boston"), "no cities on /stats");
        assertFalse(json.contains("ip-v1"), "no hashes on /stats");
    }

    @Test
    void statsSummaryWithNoDataIsEmptyNotAnError() throws Exception {
        Map<String, Object> s = store.read(c -> StatsQueries.summary(c, clock.millis()));
        assertEquals(0L, s.get("totalViews"));
        assertEquals(List.of(), s.get("pages"));
    }

    // ---- admin Visitors tab ----

    @Test
    void visitorsTabReadsRawDataImmediately() throws Exception {
        seedDay();
        service.record(TestEvents.custom("2026-12-13T10:11:00Z", "resume_download", "v1"));
        service.flushNow();
        LocalDate day = LocalDate.parse("2026-12-13");
        Map<String, Object> v = store.read(c -> VisitorsQueries.visitors(c, day, day, clock.millis()));

        @SuppressWarnings("unchecked") Map<String, Object> totals = (Map<String, Object>) v.get("totals");
        assertEquals(7L, totals.get("views"), "includes this hour's view, no rollup needed");
        assertEquals(4L, totals.get("visitors"));
        assertEquals(5L, totals.get("sessions"));
        assertEquals(0.6, (double) totals.get("bounceRate"), 1e-9);
        assertEquals(1L, totals.get("botViews"));
        assertEquals(1L, totals.get("ownerViews"));
        assertEquals(List.of(Map.of("name", "/", "sessions", 3L, "bounces", 2L),
                             Map.of("name", "/projects", "sessions", 1L, "bounces", 0L),
                             Map.of("name", "/resume", "sessions", 1L, "bounces", 1L)), v.get("entryPages"));
        assertEquals(List.of(Map.of("name", "resume_download", "count", 1L, "visitors", 1L)), v.get("customEvents"));
        assertEquals(List.of(Map.of("name", "Boston", "views", 7L, "visitors", 4L)), v.get("cities"));

        @SuppressWarnings("unchecked") List<Map<String, Object>> ips = (List<Map<String, Object>>) v.get("ipHashes");
        assertEquals("ip-v1", ips.get(0).get("ipHash"));
        assertEquals(3L, ips.get(0).get("views"));
        assertEquals(3.0 / 8, (double) ips.get(0).get("share"), 1e-9, "share of all non-owner views, bots included");
    }

    @Test
    void visitorsTabUsesRollupsForDaysPastRawRetention() throws Exception {
        long old = TestEvents.ms("2026-08-01T00:00:00Z");
        store.write(c -> {
            try (Statement s = c.createStatement()) {
                s.execute("INSERT INTO rollup_daily_visitors VALUES ('2026-08-01', 40, 12, 15, 5, 0.33, 3)");
                s.execute("INSERT INTO rollup_hourly_traffic VALUES (" + old + ", '/resume', 'DE', 'google.com', 'mobile', 40, 12)");
            }
            return null;
        });
        seedDay();
        Map<String, Object> v = store.read(c -> VisitorsQueries.visitors(c, LocalDate.parse("2026-08-01"), LocalDate.parse("2026-12-13"), clock.millis()));
        assertEquals("2026-09-15", v.get("rawFrom"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> days = (List<Map<String, Object>>) v.get("days");
        assertEquals(Map.of("day", "2026-08-01", "views", 40L, "visitors", 12L, "sessions", 15L, "bounces", 5L, "botViews", 3L), days.get(0));
        @SuppressWarnings("unchecked") Map<String, Object> totals = (Map<String, Object>) v.get("totals");
        assertEquals(47L, totals.get("views"));
        assertEquals(16L, totals.get("visitors"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> pages = (List<Map<String, Object>>) v.get("pages");
        assertEquals(Map.of("name", "/resume", "views", 41L, "visitors", 1L), pages.get(0));
    }
}
