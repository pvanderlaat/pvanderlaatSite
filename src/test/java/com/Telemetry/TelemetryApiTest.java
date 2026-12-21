package com.Telemetry;

import com.Application;
import com.Data.Auth;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The telemetry HTTP endpoints, in dev mode: no Cloudflare in front unless a test adds its
 * headers, and telemetry.db in target/test-telemetry (TELEMETRY_DIR, set in pom.xml).
 */
@SpringBootTest
@AutoConfigureMockMvc
class TelemetryApiTest {
    static final String CHROME = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    @Autowired MockMvc mvc;
    @Autowired TelemetryService telemetry;
    @Autowired TelemetryStore store;
    @Autowired StatsController stats;

    @BeforeAll
    static void devMode() {
        Application.isDev = true;
    }

    /** A random documentation-range IP per test, so rate limits and hashes don't collide. */
    private static String randomIp() {
        return "198.51.100." + ThreadLocalRandom.current().nextInt(1, 255);
    }

    private static jakarta.servlet.http.Cookie session(String token) {
        return new jakarta.servlet.http.Cookie(com.Data.AuthCookie.NAME, token);
    }

    private static MockHttpServletRequestBuilder beacon(String body, String clientIp) {
        return beacon(body, clientIp, "http://localhost", CHROME);
    }

    private static MockHttpServletRequestBuilder beacon(String body, String clientIp, String origin, String userAgent) {
        return post(IngestController.PATH)
            .contentType("text/plain;charset=UTF-8")
            .content(body)
            .header("Host", "localhost")
            .header("Origin", origin)
            .header("User-Agent", userAgent)
            .header("Accept-Language", "en-US")
            .header("CF-Connecting-IP", clientIp)
            .header("cf-ipcountry", "NL")
            .header("cf-ipcity", "Amsterdam")
            .with(r -> { r.setRemoteAddr("127.0.0.1"); return r; });
    }

    /**
     * Runs a query once the rows are written. The app's own writer thread may be holding
     * events in its current batch for up to 2 seconds, so poll until rows appear.
     */
    private List<String> query(String sql, String param) throws Exception {
        long deadline = System.currentTimeMillis() + 5_000;
        List<String> rows;
        do {
            telemetry.flushNow();
            rows = queryOnce(sql, param);
            if (!rows.isEmpty()) return rows;
            Thread.sleep(50);
        } while (System.currentTimeMillis() < deadline);
        return rows;
    }

    private List<String> queryOnce(String sql, String param) throws Exception {
        return store.read(c -> {
            List<String> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    int n = rs.getMetaData().getColumnCount();
                    while (rs.next()) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 1; i <= n; i++) sb.append(i > 1 ? "|" : "").append(rs.getString(i));
                        out.add(sb.toString());
                    }
                }
            }
            return out;
        });
    }

    private String pageviewBody(String marker) {
        return "{\"type\":\"web.pageview\",\"path\":\"/projects/9\",\"referrer\":\"https://" + marker + ".example/a?b=c\",\"sw\":390}";
    }

    @Test
    void acceptsAPageviewAndEnrichesIt() throws Exception {
        String marker = "m" + System.nanoTime();
        mvc.perform(beacon(pageviewBody(marker), randomIp())).andExpect(status().isNoContent());
        List<String> rows = query("SELECT path, referrer, country, city, browser, device_class, screen_bucket, ip_source, is_bot, is_owner,"
            + " length(ip_hash), length(net_hash), length(visitor_hash) FROM pageviews WHERE referrer_domain = ?", marker + ".example");
        assertEquals(List.of("/projects/9|https://" + marker + ".example/a|NL|Amsterdam|Chrome|desktop|<576|cloudflare|0|0|16|16|16"), rows);
    }

    @Test
    void neverStoresTheRawIp() throws Exception {
        String ip = randomIp();
        String marker = "m" + System.nanoTime();
        mvc.perform(beacon(pageviewBody(marker), ip)).andExpect(status().isNoContent());
        telemetry.flushNow();
        List<String> rows = query("SELECT * FROM pageviews WHERE referrer_domain = ?", marker + ".example");
        assertEquals(1, rows.size());
        assertFalse(rows.get(0).contains(ip));
    }

    @Test
    void worksLocallyWithoutCloudflareHeaders() throws Exception {
        String marker = "m" + System.nanoTime();
        mvc.perform(post(IngestController.PATH)
                .contentType("text/plain")
                .content(pageviewBody(marker))
                .header("Host", "localhost:8080")
                .header("Origin", "http://localhost:8080")
                .header("User-Agent", CHROME)
                .header("Accept-Language", "en"))
            .andExpect(status().isNoContent());
        assertEquals(List.of("null|peer"), query("SELECT country, ip_source FROM pageviews WHERE referrer_domain = ?", marker + ".example"));
    }

    @Test
    void allowsTheReactDevServerOriginInDevMode() throws Exception {
        mvc.perform(beacon(pageviewBody("dev"), randomIp(), "http://localhost:3000", CHROME))
            .andExpect(status().isNoContent());
    }

    @Test
    void flagsBotsAndOwnerVisits() throws Exception {
        String marker = "m" + System.nanoTime();
        mvc.perform(beacon(pageviewBody(marker + "bot"), randomIp(), "http://localhost", "Googlebot/2.1"))
            .andExpect(status().isNoContent());
        String token = Auth.createNewBearerToken();
        mvc.perform(beacon(pageviewBody(marker + "own"), randomIp()).cookie(session(token)))
            .andExpect(status().isNoContent());
        assertEquals(List.of("1|0"), query("SELECT is_bot, is_owner FROM pageviews WHERE referrer_domain = ?", marker + "bot.example"));
        assertEquals(List.of("0|1"), query("SELECT is_bot, is_owner FROM pageviews WHERE referrer_domain = ?", marker + "own.example"));
    }

    @Test
    void storesCustomEvents() throws Exception {
        String name = "test_event_" + ThreadLocalRandom.current().nextInt(1_000_000);
        mvc.perform(beacon("{\"type\":\"web.event\",\"path\":\"/resume\",\"name\":\"" + name + "\",\"props\":{\"format\":\"pdf\"}}", randomIp()))
            .andExpect(status().isNoContent());
        assertEquals(List.of("/resume|{\"format\":\"pdf\"}"), query("SELECT path, properties FROM custom_events WHERE name = ?", name));
    }

    @Test
    void rejectsAWrongOrigin() throws Exception {
        String ip = randomIp();
        mvc.perform(beacon(pageviewBody("x"), ip, "https://evil.example", CHROME)).andExpect(status().isForbidden());
        mvc.perform(beacon(pageviewBody("x"), ip, "http://localhost:3001", CHROME)).andExpect(status().isForbidden());
        mvc.perform(beacon(pageviewBody("x"), ip, "null", CHROME)).andExpect(status().isForbidden());
    }

    @Test
    void rejectsBodiesOver2Kb() throws Exception {
        String big = "{\"type\":\"web.pageview\",\"path\":\"/\",\"pad\":\"" + "x".repeat(2100) + "\"}";
        mvc.perform(beacon(big, randomIp())).andExpect(status().isPayloadTooLarge());
    }

    @Test
    void rejectsBadNamesAsBadBeacon() throws Exception {
        String ip = randomIp();
        mvc.perform(beacon("{\"type\":\"web.event\",\"name\":\"DROP TABLE\"}", ip)).andExpect(status().isBadRequest());
        mvc.perform(beacon("not json", ip)).andExpect(status().isBadRequest());
        long since = System.currentTimeMillis() - 60_000;
        String sql = "SELECT detail FROM security_events WHERE kind = 'bad_beacon' AND ts > CAST(? AS INTEGER) ORDER BY detail";
        // Other tests write bad_beacon rows too, and the writer thread may still hold one of these
        // two after the other is stored, so wait until both are there.
        List<String> kinds = query(sql, Long.toString(since));
        long deadline = System.currentTimeMillis() + 5_000;
        while (!kinds.containsAll(List.of("bad_name", "invalid_json")) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
            kinds = query(sql, Long.toString(since));
        }
        assertTrue(kinds.contains("bad_name"), kinds.toString());
        assertTrue(kinds.contains("invalid_json"), kinds.toString());
    }

    @Test
    void rateLimitsAt60RequestsAMinutePerIp() throws Exception {
        String ip = "203.0.113." + ThreadLocalRandom.current().nextInt(1, 255);
        int accepted = 0, limited = 0;
        for (int i = 0; i < 65; i++) {
            int status = mvc.perform(beacon("{\"type\":\"web.pageview\",\"path\":\"/\"}", ip)).andReturn().getResponse().getStatus();
            if (status == 204) accepted++;
            if (status == 429) limited++;
        }
        // The minute can roll over mid-test, which only allows more through.
        assertTrue(accepted >= 60, "accepted " + accepted);
        assertTrue(limited >= 1 || accepted == 65, "limited " + limited);
    }

    @Test
    void statsSummaryIsPublicAndCached() throws Exception {
        stats.clearCache();
        mvc.perform(get("/api/stats/summary"))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "max-age=300, public"))
            .andExpect(jsonPath("$.days.length()").value(30))
            .andExpect(jsonPath("$.pages").isArray())
            .andExpect(jsonPath("$.ipHashes").doesNotExist());
    }

    @Test
    void adminVisitorsNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/admin/telemetry/visitors")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/telemetry/visitors").cookie(session("nope"))).andExpect(status().isUnauthorized());
        String token = Auth.createNewBearerToken();
        mvc.perform(get("/api/admin/telemetry/visitors").cookie(session(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.views").isNumber())
            .andExpect(jsonPath("$.ipHashes").isArray());
        mvc.perform(get("/api/admin/telemetry/visitors?from=nope").cookie(session(token)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void adminVisitorsShowsAVisitWithinSeconds() throws Exception {
        String marker = "m" + System.nanoTime();
        mvc.perform(beacon(pageviewBody(marker), randomIp())).andExpect(status().isNoContent());
        query("SELECT id FROM pageviews WHERE referrer_domain = ?", marker + ".example"); // wait for the writer
        String token = Auth.createNewBearerToken();
        mvc.perform(get("/api/admin/telemetry/visitors").cookie(session(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.referrers[?(@.name == '" + marker + ".example')].views").value(1));
    }

    @Test
    void newClientRoutesServeTheApp() throws Exception {
        mvc.perform(get("/stats").accept("text/html")).andExpect(status().isOk());
        mvc.perform(get("/admin/telemetry").accept("text/html")).andExpect(status().isOk());
    }

    // ---- phase 3: element impressions and clicks ----

    @Test
    void acceptsAnInteractionBatchThroughTheSameEndpoint() throws Exception {
        String id = "t" + ThreadLocalRandom.current().nextInt(1_000_000);
        String body = "{\"type\":\"web.interaction\",\"path\":\"/projects\",\"items\":["
            + "{\"kind\":\"impression\",\"name\":\"project-card\",\"id\":\"" + id + "\",\"parents\":[\"projects-grid\"],\"ms\":1800},"
            + "{\"kind\":\"click\",\"name\":\"project-open-button\",\"id\":\"" + id + "\",\"parents\":[\"projects-grid\",\"project-card\"]}]}";
        mvc.perform(beacon(body, randomIp())).andExpect(status().isNoContent());
        assertEquals(List.of(
            "click|project-open-button|projects-grid > project-card|/projects|null|NL|Amsterdam|16",
            "impression|project-card|projects-grid|/projects|1800|NL|Amsterdam|16"),
            query("SELECT kind, name, parents, path, visible_ms, country, city, length(visitor_hash) FROM interactions"
                + " WHERE item_id = ? ORDER BY kind", id));
    }

    @Test
    void storesEachEventAtTheBrowsersTimeWhenItIsRecent() throws Exception {
        String id = "t" + ThreadLocalRandom.current().nextInt(1_000_000);
        long now = System.currentTimeMillis();
        long clickAt = now - 70_000;     // 70 s ago, batched until now
        long seenAt = now - 75_000;
        long stale = now - 20 * 60_000;  // too old: arrival time instead
        String body = "{\"type\":\"web.interaction\",\"path\":\"/projects\",\"items\":["
            + "{\"kind\":\"impression\",\"name\":\"project-card\",\"id\":\"" + id + "\",\"ms\":1800,\"t\":" + seenAt + "},"
            + "{\"kind\":\"click\",\"name\":\"project-open-button\",\"id\":\"" + id + "\",\"t\":" + clickAt + "},"
            + "{\"kind\":\"click\",\"name\":\"project-card\",\"id\":\"" + id + "\",\"t\":" + stale + "}]}";
        mvc.perform(beacon(body, randomIp())).andExpect(status().isNoContent());
        long after = System.currentTimeMillis();
        List<String> rows = query("SELECT kind || ':' || name, ts FROM interactions WHERE item_id = ? ORDER BY ts", id);
        assertEquals(3, rows.size(), rows.toString());
        assertEquals("impression:project-card|" + seenAt, rows.get(0));
        assertEquals("click:project-open-button|" + clickAt, rows.get(1));
        long arrival = Long.parseLong(rows.get(2).split("\\|")[1]);
        assertEquals("click:project-card", rows.get(2).split("\\|")[0]);
        assertTrue(arrival >= now && arrival <= after, "stale t falls back to arrival: " + rows);
    }

    @Test
    void storesAPageviewAtTheBrowsersTime() throws Exception {
        String marker = "pt" + ThreadLocalRandom.current().nextInt(1_000_000);
        long at = System.currentTimeMillis() - 3_000;
        String body = "{\"type\":\"web.pageview\",\"path\":\"/projects/9\",\"referrer\":\"https://" + marker + ".example/\",\"t\":" + at + "}";
        mvc.perform(beacon(body, randomIp())).andExpect(status().isNoContent());
        assertEquals(List.of(Long.toString(at)), query("SELECT ts FROM pageviews WHERE referrer_domain = ?", marker + ".example"));
    }

    @Test
    void dropsBadInteractionItemsAsBadBeaconAndKeepsTheRest() throws Exception {
        String id = "t" + ThreadLocalRandom.current().nextInt(1_000_000);
        String body = "{\"type\":\"web.interaction\",\"path\":\"/\",\"items\":["
            + "{\"kind\":\"click\",\"name\":\"Not Valid\",\"id\":\"" + id + "\"},"
            + "{\"kind\":\"click\",\"name\":\"home-resume-button\",\"id\":\"" + id + "\"}]}";
        long since = System.currentTimeMillis() - 1;
        mvc.perform(beacon(body, randomIp())).andExpect(status().isNoContent());
        assertEquals(List.of("home-resume-button"), query("SELECT name FROM interactions WHERE item_id = ?", id));
        List<String> details = query("SELECT detail FROM security_events WHERE kind = 'bad_beacon' AND ts >= CAST(? AS INTEGER)", Long.toString(since));
        assertTrue(details.contains("dropped 1: bad_name"), details.toString());
    }

    @Test
    void interactionItemsCountAgainstThe300EventLimit() throws Exception {
        String ip = "203.0.113." + ThreadLocalRandom.current().nextInt(1, 255);
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < 25; i++) items.append(i > 0 ? "," : "").append("{\"kind\":\"click\",\"name\":\"a\"}");
        String body = "{\"type\":\"web.interaction\",\"path\":\"/\",\"items\":[" + items + "]}";
        int limited = 0;
        for (int i = 0; i < 13; i++) { // 13 x 25 = 325 events
            if (mvc.perform(beacon(body, ip)).andReturn().getResponse().getStatus() == 429) limited++;
        }
        assertTrue(limited >= 1, "the 13th batch of 25 should pass 300 events in a minute");
    }

    @Test
    void adminElementsNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/admin/telemetry/elements")).andExpect(status().isUnauthorized());
        String token = Auth.createNewBearerToken();
        mvc.perform(get("/api/admin/telemetry/elements?path=/projects&name=project-card&id=9").cookie(session(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.elements").isArray())
            .andExpect(jsonPath("$.items").isArray())
            .andExpect(jsonPath("$.days.length()").value(30))
            .andExpect(jsonPath("$.sections").isArray());
        mvc.perform(get("/api/admin/telemetry/elements?to=bad").cookie(session(token)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void adminElementsShowsAClickWithinSeconds() throws Exception {
        String id = "t" + ThreadLocalRandom.current().nextInt(1_000_000);
        mvc.perform(beacon("{\"type\":\"web.interaction\",\"path\":\"/projects\",\"items\":[{\"kind\":\"click\","
            + "\"name\":\"project-open-button\",\"id\":\"" + id + "\",\"parents\":[\"projects-grid\",\"project-card\"]}]}", randomIp()))
            .andExpect(status().isNoContent());
        query("SELECT id FROM interactions WHERE item_id = ?", id); // wait for the writer
        String token = Auth.createNewBearerToken();
        mvc.perform(get("/api/admin/telemetry/elements?path=/projects&name=project-open-button").cookie(session(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[?(@.itemId == '" + id + "')].clicks").value(1));
    }
}
