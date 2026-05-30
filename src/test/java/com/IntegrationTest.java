package com;

import com.Data.Database;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeAll
    static void setupDatabase() {
        Application.isDev = true;
        Database.initializeDb();
        createSchema();
        insertSeedData();
    }

    private static void createSchema() {
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS RESUME (" +
            "  resume_id INTEGER PRIMARY KEY, name TEXT, title TEXT," +
            "  shortSummary TEXT, summary TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS EXPERIENCE (" +
            "  experience_id INTEGER PRIMARY KEY AUTOINCREMENT, resume_id INTEGER," +
            "  role TEXT, company TEXT, duration TEXT, description TEXT, order_text TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS EDUCATION (" +
            "  education_id INTEGER PRIMARY KEY AUTOINCREMENT, resume_id INTEGER," +
            "  degree TEXT, school TEXT, duration TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS SKILLS (" +
            "  skill_id INTEGER PRIMARY KEY AUTOINCREMENT, resume_id INTEGER, label TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS Projects (" +
            "  project_id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, category TEXT," +
            "  short_description TEXT, long_description TEXT, image_url TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS ProjectTechnologies (" +
            "  project_id INTEGER, technology_name TEXT);"
        );
        Database.writeSqlQuery(
            "CREATE TABLE IF NOT EXISTS auth (password TEXT);"
        );
    }

    private static void insertSeedData() {
        Database.writeSqlQuery(
            "INSERT INTO RESUME VALUES (1,'Phillip','Software Engineer','Brief summary.','Full summary.');"
        );
        Database.writeSqlQuery(
            "INSERT INTO EXPERIENCE (resume_id,role,company,duration,description,order_text)" +
            " VALUES (1,'Senior Engineer','Acme Corp','2020-2023','Led dev.','1');"
        );
        Database.writeSqlQuery(
            "INSERT INTO EDUCATION (resume_id,degree,school,duration)" +
            " VALUES (1,'BS Computer Science','State University','2016-2020');"
        );
        Database.writeSqlQuery(
            "INSERT INTO SKILLS (resume_id,label) VALUES (1,'Java');"
        );
        Database.writeSqlQuery(
            "INSERT INTO Projects (title,category,short_description,long_description)" +
            " VALUES ('Test Project','Web','A test project.','Detailed description.');"
        );
        Database.writeSqlQuery(
            "INSERT INTO ProjectTechnologies VALUES (1,'Java');"
        );
        String hashedPw = new BCryptPasswordEncoder().encode("testpassword");
        Database.writeSqlQuery(
            "INSERT INTO auth VALUES ('" + hashedPw + "');"
        );
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private String getValidToken() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("password", "testpassword");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/auth"), new HttpEntity<>(body, headers), Map.class);
        return (String) resp.getBody().get("auth");
    }

    // --- GET /api/resume ---

    @Test
    void getResumeReturns200WithResumeKey() {
        ResponseEntity<Map> resp = restTemplate.getForEntity(url("/api/resume"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("resume"));
    }

    @Test
    void getResumeContainsExpectedFields() {
        ResponseEntity<Map> resp = restTemplate.getForEntity(url("/api/resume"), Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> resume = (Map<String, Object>) resp.getBody().get("resume");
        assertEquals("Phillip", resume.get("name"));
        assertNotNull(resume.get("experience"));
        assertNotNull(resume.get("education"));
        assertNotNull(resume.get("skills"));
    }

    // --- GET /api/projects ---

    @Test
    void getProjectsReturns200WithProjectsKey() {
        ResponseEntity<Map> resp = restTemplate.getForEntity(url("/api/projects"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("projects"));
    }

    // --- POST /api/auth ---

    @Test
    void postAuthWithCorrectPasswordReturnsToken() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("password", "testpassword");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/auth"), new HttpEntity<>(body, headers), Map.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("auth"));
        assertNull(resp.getBody().get("error"));
    }

    @Test
    void postAuthWithWrongPasswordReturnsError() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("password", "wrongpassword");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/auth"), new HttpEntity<>(body, headers), Map.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("error"));
    }

    // --- POST /api/resume (auth-protected) ---

    @Test
    void postResumeWithoutTokenReturnsUnauthorized() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("operation", "update");
        body.add("table", "resume");
        body.add("idField", "resume_id");
        body.add("idValue", "1");
        body.add("field", "title");
        body.add("value", "Hacker");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/resume"), new HttpEntity<>(body, headers), Map.class);

        assertEquals("Unauthorized", resp.getBody().get("error"));
    }

    @Test
    void postResumeWithValidTokenUpdatesAndReturnsResume() {
        String token = getValidToken();
        assertNotNull(token, "Could not obtain auth token for test");

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("operation", "update");
        body.add("table", "resume");
        body.add("idField", "resume_id");
        body.add("idValue", "1");
        body.add("field", "title");
        body.add("value", "Updated Engineer");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set("Authorization", "Bearer " + token);

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/resume"), new HttpEntity<>(body, headers), Map.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("resume"));
    }

    // --- GET /api/ edge cases ---

    @Test
    void getDefaultApiEndpointReturnsDefaultMessage() {
        ResponseEntity<String> resp = restTemplate.getForEntity(url("/api/"), String.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertTrue(resp.getBody().contains("Default API endpoint"));
    }

    @Test
    void getUnknownEndpointReturnsUnknownMessage() {
        ResponseEntity<String> resp = restTemplate.getForEntity(url("/api/doesnotexist"), String.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertTrue(resp.getBody().contains("Unknown API endpoint"));
    }
}
