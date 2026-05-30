package com.Data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.io.IOException;

public class Projects {
    public static void writeDataToProjects(Map<String, String> params) {
        try {
            String op = params.getOrDefault("operation", "");
            if (op.isBlank()) {
                System.err.println("Missing operation for projects write");
                return;
            }

            java.util.function.Predicate<String> isSafeName = (s) -> s != null && s.matches("^[A-Za-z0-9_]+$");

            switch (op) {
                case "update": {
                    String table = params.get("table");
                    String field = params.get("field");
                    String idField = params.get("idField");
                    String idValue = params.get("idValue");
                    String idField2 = params.get("idField2");
                    String idValue2 = params.get("idValue2");
                    if (!isSafeName.test(table) || !isSafeName.test(field) || !isSafeName.test(idField) || idValue == null) {
                        System.err.println("Invalid parameters for projects update");
                        return;
                    }
                    String tableDb = mapTableName(table);
                    String sql = "UPDATE " + tableDb + " SET " + field + " = ? WHERE " + idField + " = ?";
                    java.util.List<Object> paramsList = new java.util.ArrayList<>();
                    paramsList.add(params.getOrDefault("value", ""));
                    try {
                        paramsList.add(Integer.parseInt(idValue));
                    } catch (NumberFormatException nfe) {
                        paramsList.add(idValue);
                    }
                    if (idField2 != null && idValue2 != null && isSafeName.test(idField2)) {
                        sql += " AND " + idField2 + " = ?";
                        try {
                            paramsList.add(Integer.parseInt(idValue2));
                        } catch (NumberFormatException nfe) {
                            paramsList.add(idValue2);
                        }
                    }
                    sql += ";";
                    Database.executeUpdatePrepared(sql, paramsList);
                    return;
                }
                case "delete": {
                    String table = params.get("table");
                    String idField = params.get("idField");
                    String idValue = params.get("idValue");
                    String idField2 = params.get("idField2");
                    String idValue2 = params.get("idValue2");
                    if (!isSafeName.test(table) || !isSafeName.test(idField) || idValue == null) {
                        System.err.println("Invalid parameters for projects delete");
                        return;
                    }
                    String tableDb = mapTableName(table);
                    String sql = "DELETE FROM " + tableDb + " WHERE " + idField + " = ?";
                    java.util.List<Object> paramsList = new java.util.ArrayList<>();
                    try {
                        paramsList.add(Integer.parseInt(idValue));
                    } catch (NumberFormatException nfe) {
                        paramsList.add(idValue);
                    }
                    if (idField2 != null && idValue2 != null && isSafeName.test(idField2)) {
                        sql += " AND " + idField2 + " = ?";
                        try {
                            paramsList.add(Integer.parseInt(idValue2));
                        } catch (NumberFormatException nfe) {
                            paramsList.add(idValue2);
                        }
                    }
                    sql += ";";
                    Database.executeUpdatePrepared(sql, paramsList);
                    return;
                }
                case "insert": {
                    String table = params.get("table");
                    if (table == null) return;
                    String tableLower = table.toLowerCase();
                    if ("projecttechnologies".equals(tableLower) || "project_technologies".equals(tableLower)) {
                        // add technology: expect project_id and technology_name
                        String projectId = params.get("idValue");
                        if (projectId == null) {
                            System.err.println("Missing projectId for inserting project technology");
                            return;
                        }
                        String sql = "INSERT INTO ProjectTechnologies (project_id, technology_name) VALUES (?, 'Default technology name');";
                        java.util.List<Object> p = new java.util.ArrayList<>();
                        try { p.add(Integer.parseInt(projectId)); } catch (NumberFormatException nfe) { p.add(projectId); }
                        Database.executeUpdatePrepared(sql, p);
                        return;
                    }
                    if ("projects".equals(tableLower)) {
                        // insert a new project with minimal fields
                        String title = params.getOrDefault("title", "New Project");
                        String category = params.getOrDefault("category", "Uncategorized");
                        String shortDescription = params.getOrDefault("short_description", "Default short description");
                        String longDescription = params.getOrDefault("long_description", "Default long description");
                        String sql = "INSERT INTO Projects (title, category, short_description, long_description) VALUES (?, ?, ?, ?);";
                        java.util.List<Object> p = new java.util.ArrayList<>();
                        p.add(title);
                        p.add(category);
                        p.add(shortDescription);
                        p.add(longDescription);
                        Database.executeUpdatePrepared(sql, p);
                        return;
                    }
                    System.err.println("Insert not implemented for table: " + table);
                    return;
                }
                default:
                    System.err.println("Unknown operation for projects: " + op);
            }
        } catch (Exception e) {
            System.err.println("Error in writeDataToProjects(Map): " + e.getMessage());
        }
    }

    private static String mapTableName(String table) {
        if (table == null) return table;
        String lower = table.toLowerCase();
        if ("projects".equals(lower)) return "Projects";
        if ("projecttechnologies".equals(lower) || "project_technologies".equals(lower) || "projecttechnologies".equals(lower)) return "ProjectTechnologies";
        // default: return as-is (caller should ensure safety)
        return table;
    }

    public static Map<String, Object> getDataForProjects() {
        return getDataForProjects(new HashMap<>());
    }
    public static Map<String, Object> getDataForProjects(Map<String, Object> initialData) {
        Map<String, Object> data = new HashMap<String, Object>();
        ArrayList<Map<String, String>> projectsData = Database.getSqlQuery("""
            SELECT
                p.project_id,
                p.title,
                p.category,
                p.short_description,
                p.long_description,
                p.image_url,
            IFNULL(GROUP_CONCAT(pt.technology_name, ', '), '') AS technologies
            FROM
                Projects p
            LEFT JOIN
                ProjectTechnologies pt ON p.project_id = pt.project_id
            GROUP BY p.project_id, p.title, p.category, p.short_description, p.long_description, p.image_url;
        """);
        
        data.put("projects", projectsData);
        return data;
    }

    public static Map<String, Object> getDataForProjectId(String id) {
        Map<String, Object> data = new HashMap<String, Object>();
        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(id);
        ArrayList<Map<String, String>> projectsData = Database.getSqlQueryPrepared("""
            SELECT
                p.project_id,
                p.title,
                p.category,
                p.short_description,
                p.long_description,
                p.image_url,
            IFNULL(GROUP_CONCAT(pt.technology_name, ', '), '') AS technologies
            FROM
                Projects p
            LEFT JOIN
                ProjectTechnologies pt ON p.project_id = pt.project_id
            WHERE
                p.project_id = ?
            GROUP BY p.project_id, p.title, p.category, p.short_description, p.long_description, p.image_url;
        """, params);

        data.put("projects", projectsData);
        return data;
    }

    public static Map<String, Object> getProjectImage(String id) {
        Map<String, Object> data = new HashMap<String, Object>();
        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(id);
        ArrayList<Map<String, String>> projectsData = Database.getSqlQueryPrepared("""
            SELECT
                p.image_url
            FROM
                Projects p
            WHERE
                p.project_id = ?
            ;
        """, params);

        data.put("project_" + id + "_image_url", projectsData);
        return data;
    }

    public static void uploadProjectImage(MultipartFile file, String projectId) throws IOException {
        if (file == null || file.isEmpty()) {
            System.err.println("File is empty or null");
            return;
        }

        try {
            // Create a temporary file from the multipart file
            File tempFile = File.createTempFile("project_image_", "_temp");
            file.transferTo(tempFile);

            // Upload to GCS and get the URL
            String imageUrl = Database.uploadImageToGCS(tempFile, projectId);

            // Clean up temp file
            tempFile.delete();

            if (imageUrl != null) {
                // Update the database with the image URL
                String sql = "UPDATE Projects SET image_url = ? WHERE project_id = ?;";
                java.util.List<Object> params = new java.util.ArrayList<>();
                params.add(imageUrl);
                try {
                    params.add(Integer.parseInt(projectId));
                } catch (NumberFormatException nfe) {
                    params.add(projectId);
                }
                Database.executeUpdatePrepared(sql, params);
                System.out.println("Project image updated successfully with URL: " + imageUrl);
            } else {
                System.err.println("Failed to upload image to GCS");
            }
        } catch (Exception e) {
            System.err.println("Error in uploadProjectImage: " + e.getMessage());
            e.printStackTrace();
            throw new IOException("Failed to upload project image: " + e.getMessage());
        }
    }
}



