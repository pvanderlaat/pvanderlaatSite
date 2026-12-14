package com.Telemetry;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Builders for raw telemetry rows in tests. */
final class TestEvents {
    private TestEvents() { }

    static long ms(String iso) {
        return Instant.parse(iso).toEpochMilli();
    }

    static Map<String, Object> pageview(String path, String visitor) {
        Map<String, Object> p = new HashMap<>();
        p.put("path", path);
        p.put("visitor_hash", visitor);
        p.put("ip_hash", "ip-" + visitor);
        p.put("net_hash", "net-" + visitor);
        p.put("country", "US");
        p.put("device_class", "desktop");
        p.put("browser", "Chrome");
        p.put("os", "macOS");
        p.put("city", "Boston");
        p.put("ip_source", "cloudflare");
        p.put("is_bot", false);
        p.put("is_owner", false);
        return p;
    }

    static TelemetryEvent pv(String iso, String path, String visitor) {
        return TelemetryEvent.of(TelemetryEvent.PAGEVIEW, ms(iso), pageview(path, visitor));
    }

    static TelemetryEvent pv(String iso, String path, String visitor, Map<String, Object> overrides) {
        Map<String, Object> p = pageview(path, visitor);
        p.putAll(overrides);
        return TelemetryEvent.of(TelemetryEvent.PAGEVIEW, ms(iso), p);
    }

    static TelemetryEvent custom(String iso, String name, String visitor) {
        Map<String, Object> p = pageview("/resume", visitor);
        p.remove("city");
        p.put("name", name);
        p.put("properties", "{\"format\":\"pdf\"}");
        return TelemetryEvent.of(TelemetryEvent.CUSTOM_EVENT, ms(iso), p);
    }
}
