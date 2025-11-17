package com;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Projects {
    public static void writeDataToProjects(String sql) {
        Database.writeSqlQuery(sql);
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
            GROUP_CONCAT(pt.technology_name, ', ') AS technologies
            FROM
                Projects p
            JOIN
                ProjectTechnologies pt ON p.project_id = pt.project_id
            GROUP BY p.project_id, p.title, p.category, p.short_description;
        """);
        
        data.put("projects", projectsData);
        return data;
    }

    public static Map<String, Object> getDataForProjectId(String id) {
        Map<String, Object> data = new HashMap<String, Object>();
        ArrayList<Map<String, String>> projectsData = Database.getSqlQuery("""
            SELECT
                p.project_id,
                p.title,
                p.category,
                p.short_description,
            GROUP_CONCAT(pt.technology_name, ', ') AS technologies
            FROM
                Projects p
            JOIN
                ProjectTechnologies pt ON p.project_id = pt.project_id
            WHERE
                p.project_id = """ + id + """
            GROUP BY p.project_id, p.title, p.category, p.short_description;
        """);
        
        data.put("projects", projectsData);
        return data;
    }
}



