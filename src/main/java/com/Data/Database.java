package com.Data;

import java.sql.*;
import java.util.*;

public class Database {
    private static final String JDBC_URL = "jdbc:sqlite:/pvandy.db";
    private static Connection connection = null;

    public static void initializeDb() {
        try {
            // Load the SQLite JDBC driver (optional for modern JDBC, but good practice)
            Class.forName("org.sqlite.JDBC");

            // 1. Create a connection to the database
            connection = DriverManager.getConnection(JDBC_URL);
            // System.out.println("Connection to SQLite DB established.");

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
        System.out.println("Executing prepared update: " + sql + " with params: " + params);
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
            // System.out.println("Executing sql query: " + sqlQuery);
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
            // 6. Close the connection in the finally block
            if (connection != null) {
                connection.close();
                System.out.println("Connection to SQLite DB closed.");
            }
        } catch (SQLException e) {
            // Handle close error
            System.err.println("Error closing connection: " + e.getMessage());
        }
    }
}
