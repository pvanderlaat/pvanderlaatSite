package com.Telemetry;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ingest limits (telemetry design, "Abuse controls"): 60 requests and 300 events per minute
 * per ip_hash, in fixed one-minute windows.
 */
@Component
public class RateLimiter {
    public static final int MAX_REQUESTS_PER_MINUTE = 60;
    public static final int MAX_EVENTS_PER_MINUTE = 300;
    private static final int MAX_TRACKED_KEYS = 10_000;

    /**
     * allowed: whether to accept the request. firstRejection: true for the first rejected
     * request of a key's window, so only one rate_limited security event is written per
     * minute per ip_hash and a flood can't fill the telemetry queue.
     */
    public record Decision(boolean allowed, boolean firstRejection) { }

    private static final class Window {
        long minute;
        int requests;
        int events;
        boolean rejected;
    }

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts one request carrying the given number of events. */
    public Decision check(String key, int events) {
        long minute = clock.millis() / 60_000;
        if (windows.size() > MAX_TRACKED_KEYS) windows.values().removeIf(w -> w.minute < minute);
        Window w = windows.computeIfAbsent(key, k -> new Window());
        synchronized (w) {
            if (w.minute != minute) {
                w.minute = minute;
                w.requests = 0;
                w.events = 0;
                w.rejected = false;
            }
            w.requests++;
            w.events += events;
            if (w.requests <= MAX_REQUESTS_PER_MINUTE && w.events <= MAX_EVENTS_PER_MINUTE) {
                return new Decision(true, false);
            }
            boolean first = !w.rejected;
            w.rejected = true;
            return new Decision(false, first);
        }
    }
}
