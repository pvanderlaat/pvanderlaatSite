package com.Telemetry;

import com.Application;
import com.Data.Auth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * POST /api/t/e: the beacon ingest endpoint (telemetry design, "Ingestion and privacy").
 * Checks size, origin, rate limits and names; adds geo, device and identity hashes; drops the
 * raw IP; queues the events. Returns 204 on success.
 */
@RestController
public class IngestController {
    public static final String PATH = "/api/t/e";
    public static final int MAX_BODY_BYTES = 2048;
    /** The React dev server, allowed as an origin in dev mode only. */
    static final Set<String> DEV_ORIGINS = Set.of("http://localhost:3000", "http://127.0.0.1:3000");

    private final TelemetryService telemetry;
    private final SaltService salts;
    private final ClientIpResolver ipResolver;
    private final RateLimiter rateLimiter;
    private final Clock clock;

    public IngestController(TelemetryService telemetry, SaltService salts, ClientIpResolver ipResolver,
                            RateLimiter rateLimiter, Clock clock) {
        this.telemetry = telemetry;
        this.salts = salts;
        this.ipResolver = ipResolver;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @PostMapping(PATH)
    public ResponseEntity<Void> ingest(HttpServletRequest request) throws IOException {
        long now = clock.millis();
        String userAgent = request.getHeader("User-Agent");
        ClientIpResolver.ResolvedIp client = ipResolver.resolve(request);
        byte[] salt = salts.current();
        String ipHash = Hashing.ipHash(salt, client.ip());
        String netHash = Hashing.netHash(salt, client.ip());

        String body = readLimited(request);
        if (body == null) {
            rateLimiter.check(ipHash, 0);
            security(now, "bad_beacon", userAgent, ipHash, netHash, "too_large");
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).build();
        }
        if (!originAllowed(request)) {
            rateLimiter.check(ipHash, 0);
            security(now, "bad_beacon", userAgent, ipHash, netHash, "origin");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        BeaconParser.Parsed parsed;
        try {
            parsed = BeaconParser.parse(body, request.getServerName());
        } catch (BeaconParser.BadBeaconException e) {
            RateLimiter.Decision d = rateLimiter.check(ipHash, 0);
            if (!d.allowed()) return rateLimited(d, now, userAgent, ipHash, netHash);
            security(now, "bad_beacon", userAgent, ipHash, netHash, e.getMessage());
            return ResponseEntity.badRequest().build();
        }

        List<BeaconParser.Beacon> beacons = parsed.beacons();
        RateLimiter.Decision decision = rateLimiter.check(ipHash, beacons.size() + parsed.dropped().size());
        if (!decision.allowed()) return rateLimited(decision, now, userAgent, ipHash, netHash);
        if (!parsed.dropped().isEmpty()) {
            // Bad interaction items are dropped one by one; the rest of the batch is kept.
            security(now, "bad_beacon", userAgent, ipHash, netHash,
                "dropped " + parsed.dropped().size() + ": " + String.join(",", new java.util.TreeSet<>(parsed.dropped())));
        }

        UserAgentInfo ua = UserAgentInfo.parse(userAgent);
        boolean bot = UserAgentInfo.isBot(ua, request.getHeader("Accept-Language"));
        boolean owner = isOwner(request);
        String visitorHash = Hashing.visitorHash(salt, client.ip(), userAgent);

        for (BeaconParser.Beacon b : beacons) {
            Map<String, Object> p = new HashMap<>();
            p.put("path", b.path());
            putGeo(p, request);
            p.put("browser", ua.browser());
            p.put("os", ua.os());
            p.put("device_class", ua.deviceClass());
            p.put("ip_hash", ipHash);
            p.put("net_hash", netHash);
            p.put("visitor_hash", visitorHash);
            p.put("ip_source", client.source());
            p.put("is_bot", bot);
            p.put("is_owner", owner);
            if (TelemetryEvent.PAGEVIEW.equals(b.type())) {
                p.put("referrer", b.referrer());
                p.put("referrer_domain", b.referrerDomain());
                p.put("utm_source", b.utmSource());
                p.put("screen_bucket", b.screenBucket());
            } else if (TelemetryEvent.INTERACTION.equals(b.type())) {
                p.put("kind", b.kind());
                p.put("name", b.name());
                p.put("item_id", b.itemId());
                p.put("parents", b.parents());
                p.put("visible_ms", b.visibleMs());
            } else {
                p.put("name", b.name());
                p.put("properties", b.propertiesJson());
            }
            telemetry.record(TelemetryEvent.of(b.type(), eventTime(b.clientTs(), now), p));
        }
        return ResponseEntity.noContent().build();
    }

    /** How far back a client event time is trusted. Rollups wait this long (RollupJobs). */
    static final long MAX_CLIENT_AGE_MS = 15 * 60_000L;
    /** How far ahead of the server a client clock may run. */
    static final long MAX_CLIENT_SKEW_MS = 60_000L;

    /**
     * The event's ts: the browser's own time t when it is within the last 15 minutes and not in
     * the future (allowing 60 s of clock skew); otherwise the arrival time. Batched items then
     * keep the times they happened instead of all sharing their batch's arrival time.
     */
    static long eventTime(Long clientTs, long arrival) {
        if (clientTs == null) return arrival;
        if (clientTs < arrival - MAX_CLIENT_AGE_MS || clientTs > arrival + MAX_CLIENT_SKEW_MS) return arrival;
        return clientTs;
    }

    private ResponseEntity<Void> rateLimited(RateLimiter.Decision d, long now, String ua, String ipHash, String netHash) {
        if (d.firstRejection()) security(now, "rate_limited", ua, ipHash, netHash, null);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
    }

    private void security(long now, String kind, String userAgent, String ipHash, String netHash, String detail) {
        Map<String, Object> p = new HashMap<>();
        p.put("kind", kind);
        p.put("path", PATH);
        p.put("user_agent", userAgent == null ? null : truncate(userAgent, 512));
        p.put("ip_hash", ipHash);
        p.put("net_hash", netHash);
        p.put("detail", detail);
        telemetry.record(TelemetryEvent.of(TelemetryEvent.SECURITY, now, p));
    }

    /** Cloudflare's visitor location headers; absent in dev, so the fields stay null. */
    private static void putGeo(Map<String, Object> p, HttpServletRequest request) {
        p.put("country", header(request, "cf-ipcountry", 8));
        p.put("region", header(request, "cf-region", 64));
        p.put("city", header(request, "cf-ipcity", 64));
        p.put("continent", header(request, "cf-ipcontinent", 8));
        p.put("timezone", header(request, "cf-timezone", 64));
    }

    private static String header(HttpServletRequest request, String name, int max) {
        String v = request.getHeader(name);
        if (v == null || v.isBlank()) return null;
        return truncate(v.trim(), max);
    }

    private static String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** A request with a valid admin bearer token is the site owner (tagged and left out of stats). */
    static boolean isOwner(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        return auth != null && auth.startsWith("Bearer ") && Auth.verifyBearerToken(auth.substring(7));
    }

    /**
     * The Origin must be the site itself: its host and port must equal the Host the request
     * was sent to (Cloudflare's tunnel keeps the public Host header). In dev the React dev
     * server's origin is allowed too.
     */
    static boolean originAllowed(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) return false;
        if (Application.isDev && DEV_ORIGINS.contains(origin)) return true;
        String host = request.getHeader("Host");
        if (host == null) return false;
        try {
            URI u = new URI(origin);
            if (u.getHost() == null) return false;
            String originHost = u.getHost().toLowerCase(Locale.ROOT) + (u.getPort() >= 0 ? ":" + u.getPort() : "");
            return originHost.equals(stripDefaultPort(host.toLowerCase(Locale.ROOT)));
        } catch (Exception e) {
            return false;
        }
    }

    private static String stripDefaultPort(String host) {
        if (host.endsWith(":80")) return host.substring(0, host.length() - 3);
        if (host.endsWith(":443")) return host.substring(0, host.length() - 4);
        return host;
    }

    /** The body as UTF-8, or null if it is over 2 KB. */
    static String readLimited(HttpServletRequest request) throws IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) return null;
        try (InputStream in = request.getInputStream()) {
            byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) return null;
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
}
