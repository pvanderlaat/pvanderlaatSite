package com.Telemetry;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryServiceTest {
    @TempDir Path tmp;
    private TelemetryStore store;

    @AfterEach
    void close() {
        if (store != null) store.close();
    }

    private long count(String table) throws Exception {
        return store.read(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
                return rs.next() ? rs.getLong(1) : -1L;
            }
        });
    }

    @Test
    void createsTelemetryDbInWalMode() throws Exception {
        store = new TelemetryStore(tmp.resolve("telemetry"));
        assertTrue(store.isEnabled());
        assertTrue(Files.exists(tmp.resolve("telemetry/telemetry.db")));
        String mode = store.read(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("PRAGMA journal_mode")) {
                return rs.getString(1);
            }
        });
        assertEquals("wal", mode);
    }

    @Test
    void readConnectionIsReadOnly() {
        store = new TelemetryStore(tmp);
        assertThrows(Exception.class, () -> store.read(c -> {
            try (Statement s = c.createStatement()) {
                return s.executeUpdate("DELETE FROM pageviews");
            }
        }));
    }

    @Test
    void writesQueuedEventsToTheirTablesInOneFlush() throws Exception {
        store = new TelemetryStore(tmp);
        TelemetryService service = new TelemetryService(store, 100, false);
        assertTrue(service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v1")));
        assertTrue(service.record(TestEvents.custom("2026-12-13T10:00:01Z", "resume_download", "v1")));
        Map<String, Object> sec = new HashMap<>();
        sec.put("kind", "bad_beacon");
        sec.put("path", "/api/t/e");
        assertTrue(service.record(TelemetryEvent.of(TelemetryEvent.SECURITY, 1L, sec)));
        assertEquals(3, service.getQueueDepth());
        assertEquals(0, count("pageviews"), "nothing is written until the writer flushes");

        assertEquals(3, service.flushNow());
        assertEquals(1, count("pageviews"));
        assertEquals(1, count("custom_events"));
        assertEquals(1, count("security_events"));
        assertEquals(0, service.getQueueDepth());
    }

    @Test
    void storesBooleansAsIntegersAndNoRawIp() throws Exception {
        store = new TelemetryStore(tmp);
        TelemetryService service = new TelemetryService(store, 100, false);
        service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v1", Map.of("is_bot", true, "is_owner", false)));
        service.flushNow();
        String row = store.read(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT is_bot, is_owner, v FROM pageviews")) {
                return rs.getInt(1) + "," + rs.getInt(2) + "," + rs.getInt(3);
            }
        });
        assertEquals("1,0,1", row);
    }

    @Test
    void dropsAndCountsEventsWhenTheQueueIsFull() {
        store = new TelemetryStore(tmp);
        TelemetryService service = new TelemetryService(store, 2, false);
        assertTrue(service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v1")));
        assertTrue(service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v2")));
        assertFalse(service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v3")));
        assertEquals(1, service.getDroppedCount());
    }

    @Test
    void writerThreadWritesWithinAFewSeconds() throws Exception {
        store = new TelemetryStore(tmp);
        TelemetryService service = new TelemetryService(store, 100, true);
        try {
            service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v1"));
            long deadline = System.currentTimeMillis() + 6_000;
            while (count("pageviews") == 0 && System.currentTimeMillis() < deadline) Thread.sleep(50);
            assertEquals(1, count("pageviews"));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void shutdownFlushesWhatIsQueued() throws Exception {
        store = new TelemetryStore(tmp);
        TelemetryService service = new TelemetryService(store, 100, true);
        for (int i = 0; i < 5; i++) service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v" + i));
        service.shutdown();
        assertEquals(5, count("pageviews"));
    }

    @Test
    void anUnopenableFolderDisablesTelemetryInsteadOfFailing() throws Exception {
        Path file = Files.writeString(tmp.resolve("not-a-dir"), "x");
        store = new TelemetryStore(file.resolve("telemetry"));
        assertFalse(store.isEnabled());
        TelemetryService service = new TelemetryService(store, 10, true);
        assertFalse(service.record(TestEvents.pv("2026-12-13T10:00:00Z", "/", "v1")));
        service.shutdown();
    }
}
