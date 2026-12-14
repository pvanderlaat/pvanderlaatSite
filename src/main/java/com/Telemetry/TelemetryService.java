package com.Telemetry;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * The write path (telemetry design, "Write path"): record() puts an event on a bounded queue
 * and returns at once; one writer thread drains it every 2 seconds, or sooner at 500 events,
 * and inserts each batch in a single transaction. A full queue drops the event and counts it.
 * On shutdown the writer flushes what is still queued.
 */
@Service
public class TelemetryService {
    private static final Logger log = LoggerFactory.getLogger(TelemetryService.class);

    static final int QUEUE_CAPACITY = 10_000;
    static final int MAX_BATCH = 500;
    static final long FLUSH_INTERVAL_MS = 2_000;

    /** Columns written for each event type, in insert order (after id, ts, v). */
    static final Map<String, Table> TABLES = Map.of(
        TelemetryEvent.PAGEVIEW, new Table("pageviews", List.of(
            "path", "referrer", "referrer_domain", "utm_source",
            "country", "region", "city", "continent", "timezone",
            "browser", "os", "device_class", "screen_bucket",
            "ip_hash", "net_hash", "visitor_hash", "ip_source", "is_bot", "is_owner")),
        TelemetryEvent.CUSTOM_EVENT, new Table("custom_events", List.of(
            "name", "path", "properties",
            "country", "region", "city", "continent", "timezone",
            "browser", "os", "device_class",
            "ip_hash", "net_hash", "visitor_hash", "ip_source", "is_bot", "is_owner")),
        TelemetryEvent.INTERACTION, new Table("interactions", List.of(
            "kind", "name", "item_id", "parents", "path", "visible_ms",
            "country", "region", "city", "continent", "timezone",
            "browser", "os", "device_class",
            "ip_hash", "net_hash", "visitor_hash", "ip_source", "is_bot", "is_owner")),
        TelemetryEvent.SECURITY, new Table("security_events", List.of(
            "kind", "path", "user_agent", "ip_hash", "net_hash", "detail")));

    record Table(String name, List<String> columns) {
        String insertSql() {
            String cols = "id, ts, v, " + String.join(", ", columns);
            String marks = columns.stream().map(c -> "?").collect(Collectors.joining(", "));
            return "INSERT OR IGNORE INTO " + name + " (" + cols + ") VALUES (?, ?, ?, " + marks + ")";
        }
    }

    private final TelemetryStore store;
    private final ArrayBlockingQueue<TelemetryEvent> queue;
    private final AtomicLong dropped = new AtomicLong();
    private final AtomicLong written = new AtomicLong();
    private final Thread writer;
    private volatile boolean running = true;

    @Autowired
    public TelemetryService(TelemetryStore store) {
        this(store, QUEUE_CAPACITY, true);
    }

    /** For tests: a smaller queue, and no writer thread (call flushNow instead). */
    TelemetryService(TelemetryStore store, int capacity, boolean startWriter) {
        this.store = store;
        this.queue = new ArrayBlockingQueue<>(capacity);
        if (startWriter && store.isEnabled()) {
            writer = new Thread(this::runWriter, "telemetry-writer");
            writer.setDaemon(true);
            writer.start();
        } else {
            writer = null;
        }
    }

    /** Queues an event. Never blocks; returns false if telemetry is off or the queue is full. */
    public boolean record(TelemetryEvent event) {
        if (!store.isEnabled()) return false;
        if (!queue.offer(event)) {
            dropped.incrementAndGet();
            return false;
        }
        return true;
    }

    public long getDroppedCount() { return dropped.get(); }
    public long getWrittenCount() { return written.get(); }
    public int getQueueDepth() { return queue.size(); }

    private void runWriter() {
        boolean interrupted = false;
        while (running && !interrupted) {
            List<TelemetryEvent> batch = new ArrayList<>();
            try {
                TelemetryEvent first = queue.poll(FLUSH_INTERVAL_MS, TimeUnit.MILLISECONDS);
                if (first == null) continue;
                batch.add(first);
                long deadline = System.currentTimeMillis() + FLUSH_INTERVAL_MS;
                while (batch.size() < MAX_BATCH) {
                    long wait = deadline - System.currentTimeMillis();
                    if (wait <= 0) break;
                    TelemetryEvent next = queue.poll(wait, TimeUnit.MILLISECONDS);
                    if (next == null) break;
                    batch.add(next);
                }
            } catch (InterruptedException e) {
                interrupted = true; // shutdown: write this batch; shutdown() flushes the rest
            }
            try {
                writeBatch(batch);
            } catch (RuntimeException e) {
                log.error("Telemetry writer error", e);
            }
        }
    }

    /** Drains and writes everything queued, on the calling thread. Returns events written. */
    public int flushNow() {
        int total = 0;
        List<TelemetryEvent> batch = new ArrayList<>();
        while (queue.drainTo(batch, MAX_BATCH) > 0) {
            total += writeBatch(batch);
            batch.clear();
        }
        return total;
    }

    int writeBatch(List<TelemetryEvent> batch) {
        if (batch.isEmpty()) return 0;
        try {
            int n = store.writeTransaction(c -> insertAll(c, batch));
            written.addAndGet(n);
            return n;
        } catch (SQLException e) {
            dropped.addAndGet(batch.size());
            log.error("Telemetry batch of {} events lost: {}", batch.size(), e.getMessage());
            return 0;
        }
    }

    private static int insertAll(Connection c, List<TelemetryEvent> batch) throws SQLException {
        Map<String, PreparedStatement> statements = new HashMap<>();
        int count = 0;
        try {
            for (TelemetryEvent e : batch) {
                Table table = TABLES.get(e.type());
                if (table == null) {
                    log.warn("Telemetry event type {} has no table; skipped", e.type());
                    continue;
                }
                PreparedStatement ps = statements.get(e.type());
                if (ps == null) {
                    ps = c.prepareStatement(table.insertSql());
                    statements.put(e.type(), ps);
                }
                ps.setString(1, e.id());
                ps.setLong(2, e.ts());
                ps.setInt(3, e.v());
                int i = 4;
                for (String column : table.columns()) {
                    Object value = e.payload().get(column);
                    if (value instanceof Boolean b) value = b ? 1 : 0;
                    ps.setObject(i++, value);
                }
                ps.addBatch();
                count++;
            }
            for (PreparedStatement ps : statements.values()) ps.executeBatch();
        } finally {
            for (PreparedStatement ps : statements.values()) ps.close();
        }
        return count;
    }

    @PreDestroy
    public void shutdown() {
        running = false;
        if (writer != null) {
            writer.interrupt();
            try {
                writer.join(5_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        int flushed = flushNow();
        if (flushed > 0) log.info("Telemetry flushed {} queued events on shutdown", flushed);
    }
}
