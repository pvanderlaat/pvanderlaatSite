package com.Telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {

    @Test
    void allows60RequestsAMinuteThenRejectsWithOneFirstRejection() {
        TestClock clock = new TestClock("2026-12-13T10:00:00Z");
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i < 60; i++) assertTrue(limiter.check("a", 1).allowed());
        RateLimiter.Decision first = limiter.check("a", 1);
        assertFalse(first.allowed());
        assertTrue(first.firstRejection());
        RateLimiter.Decision second = limiter.check("a", 1);
        assertFalse(second.allowed());
        assertFalse(second.firstRejection());
        assertTrue(limiter.check("b", 1).allowed(), "limits are per ip_hash");
    }

    @Test
    void limits300EventsAMinute() {
        RateLimiter limiter = new RateLimiter(new TestClock("2026-12-13T10:00:00Z"));
        for (int i = 0; i < 6; i++) assertTrue(limiter.check("a", 50).allowed());
        assertFalse(limiter.check("a", 1).allowed());
    }

    @Test
    void resetsEachMinute() {
        TestClock clock = new TestClock("2026-12-13T10:00:30Z");
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i < 61; i++) limiter.check("a", 1);
        assertFalse(limiter.check("a", 1).allowed());
        clock.set("2026-12-13T10:01:00Z");
        assertTrue(limiter.check("a", 1).allowed());
    }
}
