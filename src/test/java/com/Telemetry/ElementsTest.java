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

import static com.Telemetry.TestEvents.click;
import static com.Telemetry.TestEvents.impression;
import static com.Telemetry.TestEvents.pv;
import static org.junit.jupiter.api.Assertions.*;

/** Phase 3: interactions storage, rollup_daily_elements, pruning and the Elements tab queries. */
class ElementsTest {
    static final LocalDate DAY = LocalDate.parse("2026-12-13");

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

    /**
     * The phase 3 done-when: three visitors scroll /projects. v1 and v2 see cards 9 and 4,
     * v3 sees card 9 only; v1 opens project 9. A bot and the owner are left out.
     */
    private void seedProjectsVisit() {
        for (String v : new String[] {"v1", "v2", "v3"}) service.record(pv("2026-12-13T10:00:00Z", "/projects", v));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "projects-grid", null, null, 9000, "v1"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "projects-grid", null, null, 4000, "v2"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "project-card", "9", "projects-grid", 1000, "v1"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "project-card", "9", "projects-grid", 3000, "v2"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "project-card", "9", "projects-grid", 2000, "v3"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "project-card", "4", "projects-grid", 1500, "v1"));
        service.record(impression("2026-12-13T10:00:05Z", "/projects", "project-card", "4", "projects-grid", 2500, "v2"));
        service.record(click("2026-12-13T10:00:06Z", "/projects", "project-open-button", "9", "projects-grid > project-card", "v1"));
        service.record(TestEvents.interaction("2026-12-13T10:00:06Z", "/projects", "click", "project-open-button", "9",
            "projects-grid > project-card", null, "bot"));
        service.record(TestEvents.pv("2026-12-13T10:00:06Z", "/projects", "me", Map.of("is_owner", true)));
        service.flushNow();
        // Mark the last two as bot and owner rows directly (interactions share the identity columns).
        try {
            store.write(c -> {
                try (Statement s = c.createStatement()) {
                    s.execute("UPDATE interactions SET is_bot = 1 WHERE visitor_hash = 'bot'");
                }
                return null;
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> find(Object list, String key, String value) {
        for (Map<String, Object> row : (List<Map<String, Object>>) list) {
            if (value.equals(row.get(key))) return row;
        }
        fail("no row with " + key + "=" + value + " in " + list);
        return null;
    }

    @Test
    void writesInteractionsWithTheirOwnColumns() throws Exception {
        seedProjectsVisit();
        assertEquals(List.of("click|project-open-button|9|projects-grid > project-card|/projects|null"),
            rows("SELECT kind, name, item_id, parents, path, visible_ms FROM interactions WHERE kind = 'click' AND is_bot = 0"));
    }

    @Test
    void dailyElementRollupCountsImpressionsClicksViewersAndMedian() throws Exception {
        seedProjectsVisit();
        jobs.rollupPendingHours();
        assertEquals(List.of(
            "2026-12-13|/projects|project-card|4|2|0|2|0|2000.0",
            "2026-12-13|/projects|project-card|9|3|0|3|0|2000.0",
            "2026-12-13|/projects|project-open-button|9|0|1|0|1|null",
            "2026-12-13|/projects|projects-grid||2|0|2|0|6500.0"),
            rows("SELECT day, path, name, item_id, impressions, clicks, viewers, clickers, median_visible_ms"
                + " FROM rollup_daily_elements ORDER BY name, item_id"));
    }

    @Test
    void rollupIsRecomputedEachHourAndIdempotent() throws Exception {
        seedProjectsVisit();
        jobs.rollupPendingHours();
        service.record(click("2026-12-13T12:10:00Z", "/projects", "project-open-button", "9", "projects-grid > project-card", "v2"));
        service.flushNow();
        clock.set("2026-12-13T13:05:00Z");
        jobs.rollupPendingHours();
        assertEquals(List.of("2|2"), rows("SELECT clicks, clickers FROM rollup_daily_elements WHERE name = 'project-open-button'"));
    }

    @Test
    void pruneDeletesOldInteractions() throws Exception {
        service.record(click("2026-09-01T00:00:00Z", "/", "home-resume-button", null, "home-hero", "old"));
        service.record(click("2026-12-01T00:00:00Z", "/", "home-resume-button", null, "home-hero", "new"));
        service.flushNow();
        store.write(c -> Rollups.pruneRaw(c, clock.millis()));
        assertEquals(List.of("new"), rows("SELECT visitor_hash FROM interactions"));
    }

    @Test
    void elementsTabShowsEachElementWithCtrAndMedianVisibleTime() throws Exception {
        seedProjectsVisit();
        Map<String, Object> r = store.read(c -> ElementsQueries.elements(c, DAY, DAY, "/projects", null, null, clock.millis()));
        assertEquals(List.of("/projects"), r.get("paths"));
        Map<String, Object> card = find(r.get("elements"), "name", "project-card");
        assertEquals(5L, card.get("impressions"));
        assertEquals(0L, card.get("clicks"));
        assertEquals(3L, card.get("viewers"));
        assertEquals(2000L, card.get("medianVisibleMs"));
        Map<String, Object> button = find(r.get("elements"), "name", "project-open-button");
        assertEquals(1L, button.get("clicks"));
        assertEquals(1L, button.get("clickers"));
        assertNull(button.get("ctr"), "no impressions, so no click-through rate");
    }

    @Test
    void drillsIntoAnElementsItemsAndOneItemsDays() throws Exception {
        seedProjectsVisit();
        Map<String, Object> byItem = store.read(c -> ElementsQueries.elements(c, DAY, DAY, "/projects", "project-card", null, clock.millis()));
        assertEquals(3L, find(byItem.get("items"), "itemId", "9").get("impressions"));
        assertEquals(2L, find(byItem.get("items"), "itemId", "4").get("impressions"));
        assertNull(byItem.get("days"));

        Map<String, Object> one = store.read(c -> ElementsQueries.elements(c, DAY.minusDays(1), DAY, null, "project-open-button", "9", clock.millis()));
        @SuppressWarnings("unchecked") List<Map<String, Object>> days = (List<Map<String, Object>>) one.get("days");
        assertEquals(2, days.size());
        assertEquals(0L, days.get(0).get("clicks"));
        assertEquals(1L, days.get(1).get("clicks"));
    }

    @Test
    void clickThroughRateIsClicksPerImpression() throws Exception {
        service.record(impression("2026-12-13T10:00:00Z", "/", "home-resume-button", null, "home-hero", 1200, "v1"));
        service.record(impression("2026-12-13T10:00:00Z", "/", "home-resume-button", null, "home-hero", 1200, "v2"));
        service.record(click("2026-12-13T10:00:01Z", "/", "home-resume-button", null, "home-hero", "v1"));
        service.flushNow();
        Map<String, Object> r = store.read(c -> ElementsQueries.elements(c, DAY, DAY, "/", null, null, clock.millis()));
        assertEquals(0.5, (double) find(r.get("elements"), "name", "home-resume-button").get("ctr"), 1e-9);
    }

    @Test
    void scrollDepthIsTopLevelElementReachPerPageView() throws Exception {
        seedProjectsVisit();
        Map<String, Object> r = store.read(c -> ElementsQueries.elements(c, DAY, DAY, "/projects", null, null, clock.millis()));
        // Only projects-grid is top-level; 2 of 3 human page views reached it (the owner's view doesn't count).
        assertEquals(List.of(Map.of("name", "projects-grid", "impressions", 2L, "pageViews", 3L, "reach", 2.0 / 3)), r.get("sections"));
    }

    @Test
    void olderDaysComeFromRollups() throws Exception {
        store.write(c -> {
            try (Statement s = c.createStatement()) {
                s.execute("INSERT INTO rollup_daily_elements VALUES ('2026-08-01', '/projects', 'project-card', '9', 10, 2, 8, 2, 3000.0)");
            }
            return null;
        });
        seedProjectsVisit();
        Map<String, Object> r = store.read(c -> ElementsQueries.elements(c, LocalDate.parse("2026-08-01"), DAY, "/projects", "project-card", null, clock.millis()));
        Map<String, Object> nine = find(r.get("items"), "itemId", "9");
        assertEquals(13L, nine.get("impressions"));
        assertEquals(2L, nine.get("clicks"));
        assertEquals(11L, nine.get("viewers"), "added across the raw/rollup boundary");
        assertEquals(Math.round((3000.0 * 10 + 2000.0 * 3) / 13), nine.get("medianVisibleMs"), "impression-weighted");
    }
}
