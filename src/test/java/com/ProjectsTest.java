package com;

import com.Data.Database;
import com.Data.Projects;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProjectsTest {

    // --- mapTableName ---

    @Test
    void mapTableNameNormalizesProjects() throws Exception {
        assertEquals("Projects", invokeMapTableName("projects"));
        assertEquals("Projects", invokeMapTableName("PROJECTS"));
    }

    @Test
    void mapTableNameNormalizesProjectTechnologies() throws Exception {
        assertEquals("ProjectTechnologies", invokeMapTableName("projecttechnologies"));
        assertEquals("ProjectTechnologies", invokeMapTableName("project_technologies"));
    }

    @Test
    void mapTableNameReturnsInputAsIsForUnknownTable() throws Exception {
        assertEquals("SomeOtherTable", invokeMapTableName("SomeOtherTable"));
    }

    private String invokeMapTableName(String table) throws Exception {
        Method m = Projects.class.getDeclaredMethod("mapTableName", String.class);
        m.setAccessible(true);
        return (String) m.invoke(null, table);
    }

    // --- writeDataToProjects: update ---

    @Test
    void updateCallsExecuteUpdatePreparedWithCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "projects");
            params.put("idField", "project_id");
            params.put("idValue", "1");
            params.put("field", "title");
            params.put("value", "New Title");

            Projects.writeDataToProjects(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("UPDATE Projects SET title"),
                    anyList()
            ));
        }
    }

    @Test
    void updateWithTwoIdFieldsAppendsBothConditions() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "projecttechnologies");
            params.put("idField", "project_id");
            params.put("idValue", "1");
            params.put("idField2", "technology_name");
            params.put("idValue2", "Java");
            params.put("field", "technology_name");
            params.put("value", "TypeScript");

            Projects.writeDataToProjects(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    argThat(sql -> sql.contains("project_id") && sql.contains("technology_name")),
                    anyList()
            ));
        }
    }

    @Test
    void updateRejectsUnsafeTableName() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "projects; DROP TABLE Projects");
            params.put("idField", "project_id");
            params.put("idValue", "1");
            params.put("field", "title");
            params.put("value", "hacked");

            Projects.writeDataToProjects(params);

            db.verifyNoInteractions();
        }
    }

    // --- writeDataToProjects: delete ---

    @Test
    void deleteCallsExecuteUpdatePreparedWithCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "delete");
            params.put("table", "projects");
            params.put("idField", "project_id");
            params.put("idValue", "3");

            Projects.writeDataToProjects(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("DELETE FROM Projects WHERE project_id"),
                    argThat(list -> list.get(0).equals(3))
            ));
        }
    }

    // --- writeDataToProjects: insert ---

    @Test
    void insertProjectRunsInsertSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "insert");
            params.put("table", "projects");

            Projects.writeDataToProjects(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("INSERT INTO Projects"),
                    anyList()
            ));
        }
    }

    @Test
    void insertProjectTechnologyRunsInsertSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "insert");
            params.put("table", "projectTechnologies");
            params.put("idValue", "1");

            Projects.writeDataToProjects(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("INSERT INTO ProjectTechnologies"),
                    anyList()
            ));
        }
    }

    // --- getDataForProjects ---

    @Test
    void getDataForProjectsReturnsProjectsKey() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            ArrayList<Map<String, String>> rows = new ArrayList<>();
            Map<String, String> row = new HashMap<>();
            row.put("project_id", "1");
            row.put("title", "Test Project");
            rows.add(row);

            db.when(() -> Database.getSqlQuery(anyString())).thenReturn(rows);

            Map<String, Object> result = Projects.getDataForProjects();

            assertNotNull(result.get("projects"));
            @SuppressWarnings("unchecked")
            ArrayList<Map<String, String>> projects = (ArrayList<Map<String, String>>) result.get("projects");
            assertEquals(1, projects.size());
            assertEquals("Test Project", projects.get(0).get("title"));
        }
    }
}
