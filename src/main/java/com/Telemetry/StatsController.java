package com.Telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** GET /api/stats/summary: the public 30-day aggregates, cached 5 minutes here and at Cloudflare. */
@RestController
public class StatsController {
    private static final Logger log = LoggerFactory.getLogger(StatsController.class);
    static final Duration CACHE_FOR = Duration.ofMinutes(5);

    private record Cached(long at, Map<String, Object> body) { }

    private final TelemetryStore store;
    private final Clock clock;
    private final AtomicReference<Cached> cache = new AtomicReference<>();

    public StatsController(TelemetryStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    @GetMapping("/api/stats/summary")
    public ResponseEntity<Map<String, Object>> summary() {
        long now = clock.millis();
        Cached hit = cache.get();
        if (hit == null || now - hit.at() >= CACHE_FOR.toMillis()) {
            if (!store.isEnabled()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "telemetry disabled"));
            }
            try {
                hit = new Cached(now, store.read(c -> StatsQueries.summary(c, now)));
                cache.set(hit);
            } catch (SQLException e) {
                log.error("Stats summary failed: {}", e.getMessage());
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "unavailable"));
            }
        }
        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(CACHE_FOR).cachePublic())
            .body(hit.body());
    }

    /** For tests. */
    void clearCache() {
        cache.set(null);
    }
}
