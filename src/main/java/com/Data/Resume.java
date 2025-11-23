package com.Data;

import java.util.*;
 

public class Resume {
    public static void writeDataToResume(Map<String, String> params) {
        try {
            String op = params.getOrDefault("operation", "");
            if (op.isBlank()) {
                System.err.println("Missing operation for resume write");
                return;
            }

            // Simple whitelist for table/field names to reduce injection risk
            java.util.function.Predicate<String> isSafeName = (s) -> s != null && s.matches("^[A-Za-z0-9_]+$");

            switch (op) {
                case "update": {
                    String table = params.get("table");
                    String idField = params.get("idField");
                    String idValue = params.get("idValue");
                    String field = params.get("field");
                    String value = params.getOrDefault("value", "");
                    if (!isSafeName.test(table) || !isSafeName.test(idField) || !isSafeName.test(field) || idValue == null) {
                        System.err.println("Invalid parameters for resume update");
                        return;
                    }
                    String tableDb = table.toUpperCase();
                    String sql = "UPDATE " + tableDb + " SET " + field + " = ? WHERE " + idField + " = ?;";
                    java.util.List<Object> paramList = new java.util.ArrayList<>();
                    paramList.add(value);
                    // try to parse idValue as integer when possible
                    try {
                        paramList.add(Integer.parseInt(idValue));
                    } catch (NumberFormatException nfe) {
                        paramList.add(idValue);
                    }
                    Database.executeUpdatePrepared(sql, paramList);
                    return;
                }
                case "delete": {
                    String table = params.get("table");
                    String idField = params.get("idField");
                    String idValue = params.get("idValue");
                    if (!isSafeName.test(table) || !isSafeName.test(idField) || idValue == null) {
                        System.err.println("Invalid parameters for resume delete");
                        return;
                    }
                    String tableDb = table.toUpperCase();
                    String sql = "DELETE FROM " + tableDb + " WHERE " + idField + " = ?;";
                    java.util.List<Object> paramList = new java.util.ArrayList<>();
                    try {
                        paramList.add(Integer.parseInt(idValue));
                    } catch (NumberFormatException nfe) {
                        paramList.add(idValue);
                    }
                    Database.executeUpdatePrepared(sql, paramList);
                    return;
                }
                case "insert": {
                    String table = params.get("table");
                    if (table == null) {
                        System.err.println("Missing table for insert");
                        return;
                    }
                    if ("experience".equalsIgnoreCase(table)) {
                        Database.writeSqlQuery("INSERT INTO EXPERIENCE (resume_id) VALUES (1);");
                        return;
                    }
                    else if ("skills".equalsIgnoreCase(table)) {
                        Database.writeSqlQuery("INSERT INTO SKILLS (resume_id, label) VALUES (1, 'New Skill');");
                        return;
                    }
                    System.err.println("Insert not implemented for table: " + table);
                    return;
                }
                default:
                    System.err.println("Unknown operation for resume: " + op);
            }
        } catch (Exception e) {
            System.err.println("Error in writeDataToResume(Map): " + e.getMessage());
        }
    }

    public static Map<String, Object> getDataForResume() {
        return getDataForResume(new HashMap<>());
    }

    public static Map<String, Object> getDataForResume(Map<String, Object> initialData) {
        Map<String, Object> data = new HashMap<String, Object>();
        try {
            Map<String, Object> resumeData = Database.getSqlQueryForSingleRow("SELECT * FROM RESUME;");

            ArrayList<Map<String, String>> experienceDataFromDb = Database.getSqlQuery("SELECT * FROM EXPERIENCE;");
            resumeData.put("experience", experienceDataFromDb);

            ArrayList<Map<String, String>> educationData = Database.getSqlQuery("SELECT * FROM EDUCATION;");
            resumeData.put("education", educationData);

            ArrayList<Map<String, String>> skillsData = Database.getSqlQuery("SELECT * FROM SKILLS;");
            resumeData.put("skills", skillsData);

            data.put("resume", resumeData);
        } catch (Exception e) {
            System.err.println("SQL Error while processing resume data: " + e.getMessage());
            data.put("resume", "Error processing resume data.");
        }
        return data;
    }
}