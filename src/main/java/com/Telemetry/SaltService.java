package com.Telemetry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/**
 * Monthly hashing salt (telemetry design, "Salt handling"): a random 32-byte secret per UTC
 * month, stored in telemetry.db. It is created on first use in a month (and by the nightly job
 * on the 1st); from the 2nd, every other month's salt is deleted so old hashes can't be traced.
 * If telemetry.db is unavailable, a per-process salt is used so hashing still works.
 */
@Component
public class SaltService {
    private static final Logger log = LoggerFactory.getLogger(SaltService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TelemetryStore store;
    private final Clock clock;
    private volatile String cachedMonth;
    private volatile byte[] cachedSecret;

    public SaltService(TelemetryStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    static String monthKey(Clock clock) {
        return YearMonth.now(clock.withZone(ZoneOffset.UTC)).toString();
    }

    /** The current month's salt, creating it if needed. */
    public byte[] current() {
        String month = monthKey(clock);
        byte[] secret = cachedSecret;
        if (month.equals(cachedMonth) && secret != null) return secret;
        synchronized (this) {
            if (month.equals(cachedMonth) && cachedSecret != null) return cachedSecret;
            byte[] loaded = loadOrCreate(month);
            cachedSecret = loaded;
            cachedMonth = month;
            return loaded;
        }
    }

    private byte[] loadOrCreate(String month) {
        byte[] fresh = new byte[32];
        RANDOM.nextBytes(fresh);
        if (!store.isEnabled()) return fresh;
        try {
            return store.write(c -> {
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT OR IGNORE INTO salts (month, secret) VALUES (?, ?)")) {
                    ins.setString(1, month);
                    ins.setBytes(2, fresh);
                    ins.executeUpdate();
                }
                try (PreparedStatement sel = c.prepareStatement("SELECT secret FROM salts WHERE month = ?")) {
                    sel.setString(1, month);
                    try (ResultSet rs = sel.executeQuery()) {
                        return rs.next() ? rs.getBytes(1) : fresh;
                    }
                }
            });
        } catch (SQLException e) {
            log.warn("Could not load telemetry salt, using an in-memory one: {}", e.getMessage());
            return fresh;
        }
    }

    /**
     * Nightly: makes sure this month's salt exists and, from the 2nd of the month on, deletes
     * every other month's salt. Returns the number of salts deleted.
     */
    public int rotate() {
        current();
        if (ZonedDateTime.now(clock.withZone(ZoneOffset.UTC)).getDayOfMonth() < 2) return 0;
        if (!store.isEnabled()) return 0;
        String month = monthKey(clock);
        try {
            return store.write(c -> {
                try (PreparedStatement del = c.prepareStatement("DELETE FROM salts WHERE month <> ?")) {
                    del.setString(1, month);
                    return del.executeUpdate();
                }
            });
        } catch (SQLException e) {
            log.error("Could not delete old telemetry salts: {}", e.getMessage());
            return 0;
        }
    }
}
