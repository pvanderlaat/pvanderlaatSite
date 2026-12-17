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
 * Admin telemetry API, behind the admin session cookie. An expired or missing session gets a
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

    private record DayRange(LocalDate from, LocalDate to) { }

    /** Parses from/to (UTC days, inclusive; default the last 30), or returns an error response. */
    private Object parseRange(String from, String to, long now) {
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
        return new DayRange(fromDay, toDay);
    }

    @SuppressWarnings("unchecked")
    private ResponseEntity<Map<String, Object>> run(HttpServletRequest request, String from, String to,
                                                    RangeQuery query) {
        if (!IngestController.isOwner(request)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Unauthorized"));
        }
        long now = clock.millis();
        Object range = parseRange(from, to, now);
        if (range instanceof ResponseEntity<?> error) return (ResponseEntity<Map<String, Object>>) error;
        DayRange r = (DayRange) range;
        if (!store.isEnabled()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "telemetry disabled"));
        }
        try {
            return ResponseEntity.ok(store.read(c -> query.run(c, r.from(), r.to(), now)));
        } catch (SQLException e) {
            log.error("Admin telemetry query failed: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "unavailable"));
        }
    }

    @FunctionalInterface
    private interface RangeQuery {
        Map<String, Object> run(java.sql.Connection c, LocalDate from, LocalDate to, long now) throws SQLException;
    }

    /** GET /api/admin/telemetry/visitors?from=YYYY-MM-DD&to=YYYY-MM-DD (UTC days, inclusive; default last 30). */
    @GetMapping("/api/admin/telemetry/visitors")
    public ResponseEntity<Map<String, Object>> visitors(HttpServletRequest request,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return run(request, from, to, VisitorsQueries::visitors);
    }

    /**
     * GET /api/admin/telemetry/elements?from&to[&path=/projects][&name=project-card][&id=9]:
     * elements (filtered by page), an element's item ids, one item's days, and page sections.
     */
    @GetMapping("/api/admin/telemetry/elements")
    public ResponseEntity<Map<String, Object>> elements(HttpServletRequest request,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to,
            @RequestParam(required = false) String path, @RequestParam(required = false) String name,
            @RequestParam(required = false) String id) {
        String p = blankToNull(path), n = blankToNull(name);
        String itemId = id == null ? null : id; // "" selects elements without an id
        return run(request, from, to, (c, f, t, now) -> ElementsQueries.elements(c, f, t, p, n, n == null ? null : itemId, now));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
