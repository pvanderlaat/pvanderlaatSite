package com;

import java.sql.*;
import java.util.*;
import com.Database;

public class Resume {
    public static void writeDataToResume(String sql) {
        Database.writeSqlQuery(sql);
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