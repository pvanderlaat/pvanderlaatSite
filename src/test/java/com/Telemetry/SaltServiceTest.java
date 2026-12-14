package com.Telemetry;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class SaltServiceTest {
    @TempDir Path tmp;
    private TelemetryStore store;

    @AfterEach
    void close() {
        if (store != null) store.close();
    }

    private String months() throws Exception {
        return store.read(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT group_concat(month, ',') FROM (SELECT month FROM salts ORDER BY month)")) {
                return rs.getString(1);
            }
        });
    }

    @Test
    void createsOne32ByteSaltPerMonthAndKeepsItAcrossRestarts() throws Exception {
        store = new TelemetryStore(tmp);
        TestClock clock = new TestClock("2026-12-13T10:00:00Z");
        byte[] first = new SaltService(store, clock).current();
        assertEquals(32, first.length);
        assertArrayEquals(first, new SaltService(store, clock).current(), "a restart reuses the stored salt");
        assertEquals("2026-12", months());
    }

    @Test
    void aNewMonthGetsANewSalt() throws Exception {
        store = new TelemetryStore(tmp);
        TestClock clock = new TestClock("2026-11-30T23:59:00Z");
        SaltService salts = new SaltService(store, clock);
        byte[] nov = salts.current();
        clock.set("2026-12-01T00:01:00Z");
        byte[] dec = salts.current();
        assertFalse(java.util.Arrays.equals(nov, dec));
        assertEquals("2026-11,2026-12", months());
    }

    @Test
    void lastMonthsSaltIsKeptOnThe1stAndDeletedFromThe2nd() throws Exception {
        store = new TelemetryStore(tmp);
        TestClock clock = new TestClock("2026-11-20T12:00:00Z");
        SaltService salts = new SaltService(store, clock);
        salts.current();
        clock.set("2026-12-01T03:30:00Z");
        assertEquals(0, salts.rotate());
        assertEquals("2026-11,2026-12", months(), "rotate on the 1st creates this month's salt and keeps last month's");
        clock.set("2026-12-02T03:30:00Z");
        assertEquals(1, salts.rotate());
        assertEquals("2026-12", months());
    }

    @Test
    void worksWithoutTelemetryDb() {
        java.nio.file.Path file = tmp.resolve("not-a-dir");
        assertDoesNotThrow(() -> java.nio.file.Files.writeString(file, "x"));
        store = new TelemetryStore(file.resolve("telemetry"));
        assertFalse(store.isEnabled());
        SaltService salts = new SaltService(store, new TestClock("2026-12-13T10:00:00Z"));
        assertEquals(32, salts.current().length);
        assertEquals(0, salts.rotate());
    }
}
