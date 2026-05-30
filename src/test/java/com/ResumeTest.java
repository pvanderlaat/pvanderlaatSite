package com;

import com.Data.Database;
import com.Data.Resume;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResumeTest {

    // --- writeDataToResume: update ---

    @Test
    void updateCallsExecuteUpdatePreparedWithCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "resume");
            params.put("idField", "resume_id");
            params.put("idValue", "1");
            params.put("field", "title");
            params.put("value", "New Title");

            Resume.writeDataToResume(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("UPDATE RESUME SET title"),
                    argThat(list -> list.get(0).equals("New Title") && list.get(1).equals(1))
            ));
        }
    }

    @Test
    void updateRejectsUnsafeTableName() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "resume; DROP TABLE RESUME");
            params.put("idField", "resume_id");
            params.put("idValue", "1");
            params.put("field", "title");
            params.put("value", "hacked");

            Resume.writeDataToResume(params);

            db.verifyNoInteractions();
        }
    }

    @Test
    void updateRejectsUnsafeFieldName() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "update");
            params.put("table", "resume");
            params.put("idField", "resume_id");
            params.put("idValue", "1");
            params.put("field", "title; DROP TABLE");
            params.put("value", "hacked");

            Resume.writeDataToResume(params);

            db.verifyNoInteractions();
        }
    }

    // --- writeDataToResume: delete ---

    @Test
    void deleteCallsExecuteUpdatePreparedWithCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.executeUpdatePrepared(anyString(), anyList())).thenReturn(1);

            Map<String, String> params = new HashMap<>();
            params.put("operation", "delete");
            params.put("table", "experience");
            params.put("idField", "experience_id");
            params.put("idValue", "5");

            Resume.writeDataToResume(params);

            db.verify(() -> Database.executeUpdatePrepared(
                    contains("DELETE FROM EXPERIENCE WHERE experience_id"),
                    argThat(list -> list.get(0).equals(5))
            ));
        }
    }

    @Test
    void deleteRejectsUnsafeIdField() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "delete");
            params.put("table", "experience");
            params.put("idField", "id OR 1=1");
            params.put("idValue", "1");

            Resume.writeDataToResume(params);

            db.verifyNoInteractions();
        }
    }

    // --- writeDataToResume: insert ---

    @Test
    void insertExperienceRunsCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "insert");
            params.put("table", "experience");

            Resume.writeDataToResume(params);

            db.verify(() -> Database.writeSqlQuery(contains("INSERT INTO EXPERIENCE")));
        }
    }

    @Test
    void insertSkillsRunsCorrectSql() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, String> params = new HashMap<>();
            params.put("operation", "insert");
            params.put("table", "skills");

            Resume.writeDataToResume(params);

            db.verify(() -> Database.writeSqlQuery(contains("INSERT INTO SKILLS")));
        }
    }

    // --- getDataForResume ---

    @Test
    void getDataForResumeAssemblesAllSections() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            Map<String, Object> resumeRow = new HashMap<>();
            resumeRow.put("name", "Phillip");
            resumeRow.put("title", "Engineer");

            db.when(() -> Database.getSqlQueryForSingleRow(anyString())).thenReturn(resumeRow);
            db.when(() -> Database.getSqlQuery(anyString())).thenReturn(new ArrayList<>());

            Map<String, Object> result = Resume.getDataForResume();

            assertNotNull(result.get("resume"));
            @SuppressWarnings("unchecked")
            Map<String, Object> resume = (Map<String, Object>) result.get("resume");
            assertEquals("Phillip", resume.get("name"));
            assertNotNull(resume.get("experience"));
            assertNotNull(resume.get("education"));
            assertNotNull(resume.get("skills"));
        }
    }

    @Test
    void getDataForResumeReturnsErrorKeyOnDatabaseException() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.getSqlQueryForSingleRow(anyString()))
                    .thenThrow(new RuntimeException("DB down"));

            Map<String, Object> result = Resume.getDataForResume();

            assertNotNull(result.get("resume"));
            assertTrue(result.get("resume").toString().contains("Error"));
        }
    }
}
