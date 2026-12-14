package com.Telemetry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BeaconParserTest {

    private static BeaconParser.Beacon one(String json) throws Exception {
        List<BeaconParser.Beacon> list = BeaconParser.parse(json, "pvanderlaat.com");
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
        assertEquals(new BeaconParser.Beacon("web.pageview", "/", null, null, null, null, null, null), b);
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
            + "{\"type\":\"web.event\",\"name\":\"outbound_link\"}]", "pvanderlaat.com").size());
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
}
