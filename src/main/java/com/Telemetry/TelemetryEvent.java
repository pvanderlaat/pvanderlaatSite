package com.Telemetry;

import java.util.Map;

/**
 * The shared event envelope (telemetry design, "Event model"). The payload's keys are the
 * column names of the table the event type is written to.
 */
public record TelemetryEvent(String id, long ts, String type, int v, Map<String, Object> payload) {

    public static final String PAGEVIEW = "web.pageview";
    public static final String CUSTOM_EVENT = "web.event";
    public static final String INTERACTION = "web.interaction";
    public static final String SECURITY = "security";

    /** Payload schema version for every event type written so far. */
    public static final int VERSION = 1;

    public static TelemetryEvent of(String type, long ts, Map<String, Object> payload) {
        return new TelemetryEvent(Ulid.next(ts), ts, type, VERSION, payload);
    }
}
