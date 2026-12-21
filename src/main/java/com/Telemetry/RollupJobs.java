package com.Telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;

/**
 * Scheduled jobs: at 20 past each hour, roll up every finished hour since the last run (so
 * hours missed while the app was down are caught up); nightly, prune raw rows past 90 days
 * and rotate the hashing salt. Times are UTC.
 *
 * An hour is finished once events for it can no longer arrive: events carry the browser's own
 * time for up to 15 minutes (IngestController.eventTime), plus a minute for the write queue.
 */
@Component
public class RollupJobs {
    private static final Logger log = LoggerFactory.getLogger(RollupJobs.class);
    static final String LAST_HOUR_KEY = "rollup_last_hour";
    /** An hour is rolled up only after this long has passed since it ended. */
    static final long LATE_WINDOW_MS = IngestController.MAX_CLIENT_AGE_MS + 60_000L;

    private final TelemetryStore store;
    private final SaltService salts;
    private final Clock clock;
    private final TaskScheduler scheduler;

    public RollupJobs(TelemetryStore store, SaltService salts, Clock clock, TaskScheduler scheduler) {
        this.store = store;
        this.salts = salts;
        this.clock = clock;
        this.scheduler = scheduler;
    }

    /** Catch up shortly after startup, in case the app was down at 20 past the hour. */
    @EventListener(ApplicationReadyEvent.class)
    public void catchUpAfterStartup() {
        scheduler.schedule(this::hourly, clock.instant().plusSeconds(30));
    }

    @Scheduled(cron = "0 20 * * * *", zone = "UTC")
    public void hourly() {
        if (!store.isEnabled()) return;
        try {
            int hours = rollupPendingHours();
            if (hours > 0) log.info("Telemetry rollup: {} hour(s) aggregated", hours);
        } catch (SQLException e) {
            log.error("Telemetry hourly rollup failed: {}", e.getMessage());
        }
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    public void nightly() {
        if (!store.isEnabled()) return;
        try {
            int pruned = store.write(c -> Rollups.pruneRaw(c, clock.millis()));
            int salt = salts.rotate();
            log.info("Telemetry nightly: pruned {} raw rows, deleted {} old salt(s)", pruned, salt);
        } catch (SQLException e) {
            log.error("Telemetry nightly prune failed: {}", e.getMessage());
        }
    }

    /**
     * Rolls up each finished hour after the last one done: every hour that ended at least
     * LATE_WINDOW_MS ago. The first run starts at the oldest raw page view (at most 90 days
     * back). Returns hours done.
     */
    public int rollupPendingHours() throws SQLException {
        long now = clock.millis();
        long lastFinished = Rollups.hourStart(now - LATE_WINDOW_MS) - Rollups.HOUR_MS;
        long floor = Rollups.hourStart(now - Rollups.RAW_RETENTION_DAYS * Rollups.DAY_MS);
        Long last = store.write(c -> Rollups.readMetaLong(c, LAST_HOUR_KEY));
        long start;
        if (last != null) {
            start = Math.max(last + Rollups.HOUR_MS, floor);
        } else {
            Long oldest = store.write(c -> {
                try (PreparedStatement ps = c.prepareStatement("SELECT MIN(ts) FROM pageviews");
                     ResultSet rs = ps.executeQuery()) {
                    long v = rs.next() ? rs.getLong(1) : 0;
                    return rs.wasNull() ? null : v;
                }
            });
            start = oldest == null ? lastFinished : Math.max(Rollups.hourStart(oldest), floor);
        }
        int done = 0;
        for (long hour = start; hour <= lastFinished; hour += Rollups.HOUR_MS) {
            final long h = hour;
            store.writeTransaction(c -> {
                Rollups.rollupHour(c, h);
                Rollups.rollupDay(c, Rollups.dayOf(h), h + Rollups.HOUR_MS);
                Rollups.rollupDayElements(c, Rollups.dayOf(h), h + Rollups.HOUR_MS);
                Rollups.writeMeta(c, LAST_HOUR_KEY, Long.toString(h));
                return null;
            });
            done++;
        }
        return done;
    }
}
