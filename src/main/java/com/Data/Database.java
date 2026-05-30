package com.Data;

import java.sql.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import com.Application;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;

public class Database {
    private static final String JDBC_URL_PROD = "jdbc:sqlite:/pvandy.db";
    private static Connection connection = null;
    
    // Backup tracking
    private static long lastDbModifiedTime = 0;
    private static LocalDate lastBackupDate = null;
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private static final String GOOGLE_DRIVE_BACKUP_FOLDER = "pvandy-backup";
    private static Storage gcsStorage = null;

    public static void initializeDb() {
        try {
            // Load the SQLite JDBC driver (optional for modern JDBC, but good practice)
            Class.forName("org.sqlite.JDBC");

            // 1. Create a connection to the database
            String jdbcUrl;
            if (Application.isDev) {
                String dbPath = System.getProperty("DB_PATH", System.getenv().getOrDefault("DB_PATH", "../pvandy-test.db"));
                jdbcUrl = "jdbc:sqlite:" + dbPath;
            } else {
                jdbcUrl = JDBC_URL_PROD;
            }
            connection = DriverManager.getConnection(jdbcUrl);
            
            // Initialize Google Cloud Storage for backups
            initializeGoogleCloudStorage();
            
            // Start daily backup scheduler
            startDailyBackupScheduler();

        } catch (SQLException e) {
            // Handle error during connection or query
            System.err.println("Database Error during initialization: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            // Handle case where the SQLite JDBC driver is not found
            System.err.println("Driver not found during initialization: " + e.getMessage());
        }
    }

    public static void writeSqlQuery(String sqlQuery) {
        // Use execute for general SQL (INSERT/UPDATE/DELETE/DDL). Catch SQLExceptions
        // so callers don't need to declare throws. Log errors to stderr for now.
        try (Statement statement = connection.createStatement()) {
            statement.execute(sqlQuery);
        } catch (SQLException e) {
            System.err.println("Database Error during writeSqlQuery: " + e.getMessage());
        }
    }

    /**
     * Execute a parameterized update (INSERT/UPDATE/DELETE) using a PreparedStatement.
     * Returns number of affected rows, or -1 on error.
     */
    public static int executeUpdatePrepared(String sql, java.util.List<Object> params) {
        if (connection == null) {
            System.err.println("Database connection is null in executeUpdatePrepared");
            return -1;
        }
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (params != null) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
            }
            return ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Database Error during executeUpdatePrepared: " + e.getMessage());
            return -1;
        }
    }

    public static ArrayList<Map<String, String>> getSqlQueryPrepared(String sql, java.util.List<Object> params) {
        ArrayList<Map<String, String>> data = new ArrayList<Map<String, String>>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (params != null) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
            }
            ResultSet resultSet = ps.executeQuery();
            while (resultSet.next()) {
                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();
                Map<String, String> result = new HashMap<String, String>();
                for (int i = 1; i <= columnCount; i++) {
                    result.put(metaData.getColumnName(i), resultSet.getString(i));
                }
                data.add(result);
            }
        } catch (SQLException e) {
            System.err.println("Database Error during getSqlQueryPrepared: " + e.getMessage());
        }
        return data;
    }

    public static Map<String, Object> getSqlQueryForSingleRow(String sqlQuery) {
        Map<String, Object> res = new HashMap<String, Object>();
        ArrayList<Map<String, String>> dataForSingleRow = getSqlQuery(sqlQuery);
        for (Map.Entry<String, String> entry : dataForSingleRow.get(0).entrySet()) {
            res.put(entry.getKey(), entry.getValue());
        }
        return res;
    }

    public static ArrayList<Map<String, String>> getSqlQuery(String sqlQuery) {
        ArrayList<Map<String, String>> data = new ArrayList<Map<String, String>>();
        try (Statement statement = connection.createStatement()) {
            ResultSet resultSet = statement.executeQuery(sqlQuery);
            
            while (resultSet.next()) {
                // Get metadata to determine column count and names
                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();
                Map<String, String> result = new HashMap<String, String>();
                for (int i = 1; i <= columnCount; i++) {
                    // 1. Get the column name (used as the map key)
                    String columnName = metaData.getColumnName(i);

                    // 2. Get the column value as a String (used as the map value)
                    // resultSet.getString() is robust and works well for most types in this
                    // scenario
                    String columnValue = resultSet.getString(i);

                    // Put the key-value pair into the map
                    result.put(columnName, columnValue);
                }
                data.add(result);
            }

        } catch (SQLException e) {
            System.err.println("Database Error during query: " + e.getMessage());
        }
        return data;
    }

    public static void closeConnection() {
        try {
            // Shutdown the backup scheduler
            scheduler.shutdown();
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
            
            // 6. Close the connection in the finally block
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException e) {
            // Handle close error
            System.err.println("Error closing connection: " + e.getMessage());
        } catch (InterruptedException e) {
            System.err.println("Error shutting down scheduler: " + e.getMessage());
            scheduler.shutdownNow();
        }
    }

    /**
     * Initialize Google Cloud Storage connection for backups.
     * Expects credentials at ./credentials.json
     */
    private static void initializeGoogleCloudStorage() {
        try {
            // String credentialsPath = "credentials.json";
            String credentialsPath = "./../../../../../credentials.json";
            File credFile = new File(credentialsPath);
            
            if (!credFile.exists()) {
                System.out.println("Google Cloud credentials not found. Database backups to Google Drive will be disabled.");
                System.out.println("To enable backups, create " + credentialsPath + " with your Google Cloud credentials.");
                return;
            }
            
            GoogleCredentials credentials = GoogleCredentials.fromStream(
                new FileInputStream(credentialsPath));
            
            gcsStorage = StorageOptions.newBuilder()
                .setCredentials(credentials)
                .build()
                .getService();
            
            System.out.println("Google Cloud Storage initialized successfully for backups.");
        } catch (IOException e) {
            System.err.println("Error initializing Google Cloud Storage: " + e.getMessage());
        }
    }

    /**
     * Start a scheduled task that runs daily at midnight to check and backup the database.
     */
    private static void startDailyBackupScheduler() {
        // Calculate delay until next midnight
        long delayUntilMidnight = calculateDelayUntilMidnight();
        
        scheduler.scheduleAtFixedRate(
            Database::performDailyBackupCheck,
            delayUntilMidnight,
            TimeUnit.DAYS.toSeconds(1),
            TimeUnit.SECONDS
        );
        
        System.out.println("Daily database backup scheduler started. Next backup check in " + 
            (delayUntilMidnight / 3600) + " hours.");
    }

    /**
     * Calculate the delay in seconds until the next midnight.
     */
    private static long calculateDelayUntilMidnight() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime midnight = now.toLocalDate().atStartOfDay().plusDays(1);
        return java.time.Duration.between(now, midnight).getSeconds();
    }

    /**
     * Perform the daily check: if DB has changed and it's a new day, backup to Google Drive.
     */
    private static void performDailyBackupCheck() {
        try {
            LocalDate today = LocalDate.now();
            
            // Only backup once per day
            if (lastBackupDate != null && lastBackupDate.equals(today)) {
                return;
            }
            
            String dbPath = Application.isDev ? "../pvandy-test.db" : "/pvandy.db";
            File dbFile = new File(dbPath);
            
            if (!dbFile.exists()) {
                System.err.println("Database file not found at: " + dbPath);
                return;
            }
            
            long currentModifiedTime = dbFile.lastModified();
            
            // Check if database has been modified since last backup
            if (currentModifiedTime > lastDbModifiedTime) {
                System.out.println("Database has been modified. Backing up to Google Drive...");
                backupToGoogleDrive(dbFile, today);
                lastDbModifiedTime = currentModifiedTime;
                lastBackupDate = today;
            } else {
                System.out.println("Database has not been modified since last backup. Skipping backup.");
            }
        } catch (Exception e) {
            System.err.println("Error during daily backup check: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Upload an image file to Google Cloud Storage and return the public URL.
     * Uses the dev or prod bucket based on Application.isDev flag.
     * 
     * @param file The image file to upload
     * @param projectId The project ID for naming the file
     * @return The public URL of the uploaded image, or null on error
     */
    public static String uploadImageToGCS(File file, String projectId) {
        if (gcsStorage == null) {
            System.out.println("Google Cloud Storage is not initialized. Image upload disabled.");
            return null;
        }
        
        try {
            byte[] fileContent = Files.readAllBytes(file.toPath());
            
            // Determine bucket name based on environment
            String bucketName = Application.isDev ? "pvandy-images-dev" : "pvanderlaat-images";
            
            // Create unique filename: projectId_timestamp_originalname
            String timestamp = System.currentTimeMillis() + "";
            String originalFilename = file.getName();
            String filename = projectId + "_" + timestamp + "_" + originalFilename;
            
            BlobId blobId = BlobId.of(bucketName, filename);
            BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType("image/*")
                .build();
            
            gcsStorage.create(blobInfo, fileContent);
            
            // Return the public URL for the image
            String imageUrl = String.format("https://storage.googleapis.com/%s/%s", bucketName, filename);
            
            System.out.println("Image successfully uploaded to GCS: " + imageUrl);
            return imageUrl;
        } catch (IOException e) {
            System.err.println("Error uploading image to GCS: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Upload the database file to Google Cloud Storage (Google Drive equivalent).
     * Creates a timestamped backup file.
     */
    private static void backupToGoogleDrive(File dbFile, LocalDate backupDate) {
        if (gcsStorage == null) {
            System.out.println("Google Cloud Storage is not initialized. Skipping backup.");
            return;
        }
        
        try {
            byte[] fileContent = Files.readAllBytes(dbFile.toPath());
            
            // Create a timestamped backup filename
            String timestamp = backupDate.getYear() + "-" + backupDate.getMonthValue() + "-" + backupDate.getDayOfMonth();
            String backupFileName = "pvandy_backup_" + timestamp + ".db";
            
            BlobId blobId = BlobId.of(GOOGLE_DRIVE_BACKUP_FOLDER, backupFileName);
            BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType("application/octet-stream")
                .build();
            
            gcsStorage.create(blobInfo, fileContent);
            
            System.out.println("Database backup successfully uploaded to Google Drive: " + backupFileName);
        } catch (IOException e) {
            System.err.println("Error uploading backup to Google Drive: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
