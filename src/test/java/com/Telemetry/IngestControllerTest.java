package com.Telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The event time rule: trust the browser's t for 15 minutes back and 60 s ahead. */
class IngestControllerTest {
    private static final long ARRIVAL = TestEvents.ms("2026-12-13T13:30:25Z");
    private static final long MINUTE = 60_000L;

    @Test
    void usesTheClientTimeWithinTheLast15Minutes() {
        assertEquals(ARRIVAL - 75_000, IngestController.eventTime(ARRIVAL - 75_000, ARRIVAL));
        assertEquals(ARRIVAL - 15 * MINUTE, IngestController.eventTime(ARRIVAL - 15 * MINUTE, ARRIVAL));
        assertEquals(ARRIVAL, IngestController.eventTime(ARRIVAL, ARRIVAL));
    }

    @Test
    void allows60SecondsOfClockSkewIntoTheFuture() {
        assertEquals(ARRIVAL + MINUTE, IngestController.eventTime(ARRIVAL + MINUTE, ARRIVAL));
        assertEquals(ARRIVAL, IngestController.eventTime(ARRIVAL + MINUTE + 1, ARRIVAL));
    }

    @Test
    void fallsBackToTheArrivalTime() {
        assertEquals(ARRIVAL, IngestController.eventTime(null, ARRIVAL));
        assertEquals(ARRIVAL, IngestController.eventTime(ARRIVAL - 15 * MINUTE - 1, ARRIVAL));
        assertEquals(ARRIVAL, IngestController.eventTime(0L, ARRIVAL));
        assertEquals(ARRIVAL, IngestController.eventTime(Long.MAX_VALUE, ARRIVAL));
    }
}
