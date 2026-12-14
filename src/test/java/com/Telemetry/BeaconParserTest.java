package com.Telemetry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BeaconParserTest {

    private static BeaconParser.Beacon one(String json) throws Exception {
        List<BeaconParser.Beacon> list = BeaconParser.parse(json, "pvanderlaat.com").beacons();
        assertEquals(1, list.size());
        return list.get(0);
    }

    private static String reason(String json) {
        return assertThrows(BeaconParser.BadBeaconException.class, () -> BeaconParser.parse(json, "pvanderlaat.com")).getMessage();
    }

    @Test
    void parsesAPageview() throws Exception {
        BeaconParser.Beacon b = one("{\"type\":\"web.pageview\",\"path\":\"/projects/9\","
            + "\"referrer\":\"https://www.Google.com/search?q=secret#frag\",\"sw\":1440,\"utm_source\":\" Newsletter \"}");
        assertEquals("web.pageview", b.type());
        assertEquals("/projects/9", b.path());
        assertEquals("https://www.google.com/search", b.referrer());
        assertEquals("google.com", b.referrerDomain());
        assertEquals("1200-1599", b.screenBucket());
        assertEquals("newsletter", b.utmSource());
    }

    @Test
    void unknownPathsBecomeOther() throws Exception {
        assertEquals("(other)", one("{\"type\":\"web.pageview\",\"path\":\"/wp-login.php\"}").path());
        assertEquals("(other)", one("{\"type\":\"web.pageview\"}").path());
        assertEquals("/resume", one("{\"type\":\"web.pageview\",\"path\":\"/resume/?x=1\"}").path());
        assertEquals("/", one("{\"type\":\"web.pageview\",\"path\":\"/\"}").path());
    }

    @Test
    void dropsTheSitesOwnReferrerAndNonHttpReferrers() throws Exception {
        assertNull(one("{\"type\":\"web.pageview\",\"path\":\"/\",\"referrer\":\"https://pvanderlaat.com/resume\"}").referrer());
        assertNull(one("{\"type\":\"web.pageview\",\"path\":\"/\",\"referrer\":\"android-app://com.slack\"}").referrerDomain());
        assertNull(one("{\"type\":\"web.pageview\",\"path\":\"/\",\"referrer\":\"\"}").referrer());
    }

    @Test
    void dropsUnknownFields() throws Exception {
        BeaconParser.Beacon b = one("{\"type\":\"web.pageview\",\"path\":\"/\",\"ip\":\"1.2.3.4\",\"cookie\":\"x\"}");
        assertEquals(BeaconParser.Beacon.pageview("/", null, null, null, null, null), b);
    }

    @Test
    void parsesACustomEventAndKeepsOnlySimpleProperties() throws Exception {
        BeaconParser.Beacon b = one("{\"type\":\"web.event\",\"path\":\"/projects\",\"name\":\"project_click\","
            + "\"props\":{\"projectId\":9,\"ok\":true,\"bad key\":1,\"nested\":{\"a\":1},\"label\":\"x\"}}");
        assertEquals("project_click", b.name());
        assertEquals("{\"projectId\":9,\"ok\":true,\"label\":\"x\"}", b.propertiesJson());
    }

    @Test
    void acceptsAnArrayOfEvents() throws Exception {
        assertEquals(2, BeaconParser.parse("[{\"type\":\"web.pageview\",\"path\":\"/\"},"
            + "{\"type\":\"web.event\",\"name\":\"outbound_link\"}]", "pvanderlaat.com").beacons().size());
    }

    @Test
    void rejectsBadBeacons() {
        assertEquals("invalid_json", reason("not json"));
        assertEquals("empty", reason("[]"));
        assertEquals("unknown_type", reason("{\"type\":\"web.perf\"}"));
        assertEquals("bad_name", reason("{\"type\":\"web.event\",\"name\":\"Bad Name!\"}"));
        assertEquals("bad_name", reason("{\"type\":\"web.event\",\"name\":\"" + "a".repeat(49) + "\"}"));
        assertEquals("bad_name", reason("{\"type\":\"web.event\"}"));
        assertEquals("not_an_object", reason("[1]"));
        assertEquals("too_many_events", reason("[" + "{\"type\":\"web.pageview\"},".repeat(50) + "{\"type\":\"web.pageview\"}]"));
    }

    @Test
    void bucketsScreenWidths() {
        assertEquals("<576", BeaconParser.screenBucket(390));
        assertEquals("768-991", BeaconParser.screenBucket(820));
        assertEquals("1600+", BeaconParser.screenBucket(2560));
        assertNull(BeaconParser.screenBucket(0));
    }

    // ---- web.interaction (phase 3) ----

    private static BeaconParser.Parsed interactions(String items) throws Exception {
        return BeaconParser.parse("{\"type\":\"web.interaction\",\"path\":\"/projects\",\"items\":[" + items + "]}", "pvanderlaat.com");
    }

    @Test
    void parsesImpressionsAndClicks() throws Exception {
        BeaconParser.Parsed p = interactions(
            "{\"kind\":\"impression\",\"name\":\"project-card\",\"id\":\"9\",\"parents\":[\"projects-grid\"],\"ms\":2300},"
            + "{\"kind\":\"click\",\"name\":\"project-open-button\",\"id\":\"9\",\"parents\":[\"projects-grid\",\"project-card\"],\"ms\":5}");
        assertEquals(List.of(), p.dropped());
        assertEquals(List.of(
            BeaconParser.Beacon.interaction("/projects", "impression", "project-card", "9", "projects-grid", 2300L, null),
            BeaconParser.Beacon.interaction("/projects", "click", "project-open-button", "9", "projects-grid > project-card", null, null)),
            p.beacons());
    }

    @Test
    void topLevelElementsHaveNoParentsAndEmptyIdsAreNull() throws Exception {
        BeaconParser.Parsed p = interactions("{\"kind\":\"impression\",\"name\":\"home-hero\",\"id\":\"\",\"parents\":[],\"ms\":1000}");
        assertEquals(BeaconParser.Beacon.interaction("/projects", "impression", "home-hero", null, null, 1000L, null), p.beacons().get(0));
    }

    @Test
    void readsTheClientEventTimeOnPageviewsAndInteractionItems() throws Exception {
        assertEquals(1765720000000L, one("{\"type\":\"web.pageview\",\"path\":\"/\",\"t\":1765720000000}").clientTs());
        BeaconParser.Parsed p = interactions(
            "{\"kind\":\"impression\",\"name\":\"home-hero\",\"ms\":1000,\"t\":1765720000000},"
            + "{\"kind\":\"click\",\"name\":\"home-hero\",\"t\":1765720004000}");
        assertEquals(List.of(1765720000000L, 1765720004000L), p.beacons().stream().map(BeaconParser.Beacon::clientTs).toList());
    }

    @Test
    void ignoresAMissingOrNonIntegerClientTime() throws Exception {
        for (String t : List.of("", ",\"t\":\"1765720000000\"", ",\"t\":1765720000000.5", ",\"t\":null", ",\"t\":1e40")) {
            assertNull(one("{\"type\":\"web.pageview\",\"path\":\"/\"" + t + "}").clientTs(), t);
            assertNull(interactions("{\"kind\":\"click\",\"name\":\"home-hero\"" + t + "}").beacons().get(0).clientTs(), t);
        }
    }

    @Test
    void capsVisibleTimeAt10Minutes() throws Exception {
        assertEquals(600_000L, interactions("{\"kind\":\"impression\",\"name\":\"home-hero\",\"ms\":9999999}").beacons().get(0).visibleMs());
        assertEquals(0L, interactions("{\"kind\":\"impression\",\"name\":\"home-hero\",\"ms\":-5}").beacons().get(0).visibleMs());
    }

    @Test
    void dropsBadItemsButKeepsTheRestOfTheBatch() throws Exception {
        BeaconParser.Parsed p = interactions(
            "{\"kind\":\"impression\",\"name\":\"Project Card\"},"
            + "{\"kind\":\"impression\",\"name\":\"" + "a".repeat(49) + "\"},"
            + "{\"kind\":\"click\",\"name\":\"ok\",\"id\":\"" + "x".repeat(33) + "\"},"
            + "{\"kind\":\"hover\",\"name\":\"ok\"},"
            + "{\"kind\":\"click\",\"name\":\"ok\",\"parents\":[\"Bad Parent\"]},"
            + "{\"kind\":\"click\",\"name\":\"ok\",\"id\":\"" + "x".repeat(32) + "\"}");
        assertEquals(List.of("bad_name", "bad_name", "bad_id", "bad_kind", "bad_parents"), p.dropped());
        assertEquals(1, p.beacons().size());
        assertEquals("x".repeat(32), p.beacons().get(0).itemId());
    }

    @Test
    void anInteractionMessageNeedsItems() {
        assertEquals("empty", reason("{\"type\":\"web.interaction\",\"path\":\"/\"}"));
        assertEquals("empty", reason("{\"type\":\"web.interaction\",\"path\":\"/\",\"items\":[]}"));
    }

    @Test
    void interactionItemsCountTowardTheEventLimit() {
        String item = "{\"kind\":\"click\",\"name\":\"a\"},";
        String body = "{\"type\":\"web.interaction\",\"path\":\"/\",\"items\":[" + item.repeat(50) + "{\"kind\":\"click\",\"name\":\"a\"}]}";
        assertEquals("too_many_events", reason(body));
    }
}
