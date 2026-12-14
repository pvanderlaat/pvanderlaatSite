package com.Telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Admin telemetry API, behind the existing bearer token. An expired or missing token gets a
 * 401, and the page sends you back to /auth.
 */
@RestController
public class AdminTelemetryController {
    private static final Logger log = LoggerFactory.getLogger(AdminTelemetryController.class);
    static final int MAX_RANGE_DAYS = 3 * 366;

    private final TelemetryStore store;
    private final Clock clock;

    public AdminTelemetryController(TelemetryStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    /** GET /api/admin/telemetry/visitors?from=YYYY-MM-DD&to=YYYY-MM-DD (UTC days, inclusive; default last 30). */
    @GetMapping("/api/admin/telemetry/visitors")
    public ResponseEntity<Map<String, Object>> visitors(HttpServletRequest request,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        if (!IngestController.isOwner(request)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        long now = clock.millis();
        LocalDate today = Rollups.dayOf(now);
        LocalDate toDay, fromDay;
        try {
            toDay = to == null || to.isBlank() ? today : LocalDate.parse(to);
            fromDay = from == null || from.isBlank() ? toDay.minusDays(29) : LocalDate.parse(from);
        } catch (DateTimeParseException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Dates must be YYYY-MM-DD"));
        }
        if (toDay.isAfter(today)) toDay = today;
        if (fromDay.isAfter(toDay) || fromDay.isBefore(toDay.minusDays(MAX_RANGE_DAYS))) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid date range"));
        }
        if (!store.isEnabled()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "telemetry disabled"));
        }
        final LocalDate f = fromDay, t = toDay;
        try {
            return ResponseEntity.ok(store.read(c -> VisitorsQueries.visitors(c, f, t, now)));
        } catch (SQLException e) {
            log.error("Visitors query failed: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "unavailable"));
        }
    }
}
