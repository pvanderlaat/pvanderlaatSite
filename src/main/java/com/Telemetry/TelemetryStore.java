package com.Telemetry;

import com.Application;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.sqlite.SQLiteConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Owns telemetry.db: a separate SQLite file in WAL mode with synchronous=NORMAL.
 * One write connection (writer thread and scheduled jobs) and one read-only connection
 * (dashboards). Each connection is used by one thread at a time.
 *
 * The folder is TELEMETRY_DIR (system property or env), else /telemetry in production and
 * ../telemetry in dev (the same layout as ../pvandy-test.db). If the folder or file can't be
 * opened, telemetry is disabled: events are discarded and dashboards return empty data.
 */
@Component
public class TelemetryStore {
    private static final Logger log = LoggerFactory.getLogger(TelemetryStore.class);

    static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS pageviews (
            id TEXT PRIMARY KEY, ts INTEGER NOT NULL, v INTEGER NOT NULL,
            path TEXT NOT NULL, referrer TEXT, referrer_domain TEXT, utm_source TEXT,
            country TEXT, region TEXT, city TEXT, continent TEXT, timezone TEXT,
            browser TEXT, os TEXT, device_class TEXT, screen_bucket TEXT,
            ip_hash TEXT, net_hash TEXT, visitor_hash TEXT, ip_source TEXT,
            is_bot INTEGER NOT NULL DEFAULT 0, is_owner INTEGER NOT NULL DEFAULT 0)
        """,
        "CREATE INDEX IF NOT EXISTS pageviews_ts ON pageviews(ts)",
        "CREATE INDEX IF NOT EXISTS pageviews_visitor_ts ON pageviews(visitor_hash, ts)",
        """
        CREATE TABLE IF NOT EXISTS custom_events (
            id TEXT PRIMARY KEY, ts INTEGER NOT NULL, v INTEGER NOT NULL,
            name TEXT NOT NULL, path TEXT, properties TEXT,
            country TEXT, region TEXT, city TEXT, continent TEXT, timezone TEXT,
            browser TEXT, os TEXT, device_class TEXT,
            ip_hash TEXT, net_hash TEXT, visitor_hash TEXT, ip_source TEXT,
            is_bot INTEGER NOT NULL DEFAULT 0, is_owner INTEGER NOT NULL DEFAULT 0)
        """,
        "CREATE INDEX IF NOT EXISTS custom_events_ts ON custom_events(ts)",
        """
        CREATE TABLE IF NOT EXISTS interactions (
            id TEXT PRIMARY KEY, ts INTEGER NOT NULL, v INTEGER NOT NULL,
            kind TEXT NOT NULL, name TEXT NOT NULL, item_id TEXT, parents TEXT, path TEXT NOT NULL, visible_ms INTEGER,
            country TEXT, region TEXT, city TEXT, continent TEXT, timezone TEXT,
            browser TEXT, os TEXT, device_class TEXT,
            ip_hash TEXT, net_hash TEXT, visitor_hash TEXT, ip_source TEXT,
            is_bot INTEGER NOT NULL DEFAULT 0, is_owner INTEGER NOT NULL DEFAULT 0)
        """,
        "CREATE INDEX IF NOT EXISTS interactions_ts ON interactions(ts)",
        """
        CREATE TABLE IF NOT EXISTS security_events (
            id TEXT PRIMARY KEY, ts INTEGER NOT NULL, v INTEGER NOT NULL,
            kind TEXT NOT NULL, path TEXT, user_agent TEXT, ip_hash TEXT, net_hash TEXT, detail TEXT)
        """,
        "CREATE INDEX IF NOT EXISTS security_events_ts ON security_events(ts)",
        "CREATE TABLE IF NOT EXISTS salts (month TEXT PRIMARY KEY, secret BLOB NOT NULL)",
        """
        CREATE TABLE IF NOT EXISTS rollup_hourly_traffic (
            hour INTEGER NOT NULL, path TEXT NOT NULL, country TEXT NOT NULL,
            referrer_domain TEXT NOT NULL, device_class TEXT NOT NULL,
            views INTEGER NOT NULL, visitors INTEGER NOT NULL,
            PRIMARY KEY (hour, path, country, referrer_domain, device_class))
        """,
        """
        CREATE TABLE IF NOT EXISTS rollup_daily_visitors (
            day TEXT PRIMARY KEY, views INTEGER NOT NULL, visitors INTEGER NOT NULL,
            sessions INTEGER NOT NULL, bounces INTEGER NOT NULL, bounce_rate REAL NOT NULL,
            bot_views INTEGER NOT NULL)
        """,
        """
        CREATE TABLE IF NOT EXISTS rollup_daily_elements (
            day TEXT NOT NULL, path TEXT NOT NULL, name TEXT NOT NULL, item_id TEXT NOT NULL,
            impressions INTEGER NOT NULL, clicks INTEGER NOT NULL,
            viewers INTEGER NOT NULL, clickers INTEGER NOT NULL, median_visible_ms REAL,
            PRIMARY KEY (day, path, name, item_id))
        """,
        // Bookkeeping, e.g. the last hour the rollup job finished.
        "CREATE TABLE IF NOT EXISTS telemetry_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
    };

    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    private final Path dbFile;
    private Connection writeConnection;
    private Connection readConnection;
    private final Object writeLock = new Object();
    private final Object readLock = new Object();

    @Autowired
    public TelemetryStore() {
        this(resolveDir());
    }

    public TelemetryStore(Path dir) {
        this.dbFile = dir.resolve("telemetry.db");
        try {
            Files.createDirectories(dir);
            writeConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
            try (Statement s = writeConnection.createStatement()) {
                s.execute("PRAGMA journal_mode=WAL");
                s.execute("PRAGMA synchronous=NORMAL");
                s.execute("PRAGMA busy_timeout=5000");
                for (String ddl : SCHEMA) s.execute(ddl);
            }
            SQLiteConfig readConfig = new SQLiteConfig();
            readConfig.setReadOnly(true);
            readConfig.setBusyTimeout(5000);
            readConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile, readConfig.toProperties());
            log.info("Telemetry database open at {}", dbFile.toAbsolutePath());
        } catch (Exception e) {
            log.warn("Telemetry disabled: cannot open {}: {}", dbFile.toAbsolutePath(), e.getMessage());
            close();
        }
    }

    static Path resolveDir() {
        String configured = System.getProperty("TELEMETRY_DIR", System.getenv("TELEMETRY_DIR"));
        if (configured != null && !configured.isBlank()) return Paths.get(configured);
        return Paths.get(Application.isDev ? "../telemetry" : "/telemetry");
    }

    public boolean isEnabled() {
        return writeConnection != null && readConnection != null;
    }

    public Path getDbFile() {
        return dbFile;
    }

    /** Runs work on the write connection. Callers wanting a transaction manage autocommit. */
    public <T> T write(SqlWork<T> work) throws SQLException {
        if (!isEnabled()) throw new SQLException("telemetry disabled");
        synchronized (writeLock) {
            return work.run(writeConnection);
        }
    }

    /** Runs work in one transaction on the write connection. */
    public <T> T writeTransaction(SqlWork<T> work) throws SQLException {
        return write(c -> {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        });
    }

    public <T> T read(SqlWork<T> work) throws SQLException {
        if (!isEnabled()) throw new SQLException("telemetry disabled");
        synchronized (readLock) {
            return work.run(readConnection);
        }
    }

    @PreDestroy
    public void close() {
        synchronized (writeLock) {
            closeQuietly(writeConnection);
            writeConnection = null;
        }
        synchronized (readLock) {
            closeQuietly(readConnection);
            readConnection = null;
        }
    }

    private static void closeQuietly(Connection c) {
        if (c == null) return;
        try { c.close(); } catch (SQLException ignored) { }
    }
}
