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

    private ResponseEntity<Map> signIn() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("password", "testpassword");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        return restTemplate.postForEntity(url("/api/auth"), new HttpEntity<>(body, headers), Map.class);
    }

    /** Signs in and returns the "pv_session=..." pair to send back in a Cookie header. */
    private String getSessionCookie() {
        String setCookie = signIn().getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie, "Sign-in should set the session cookie");
        return setCookie.split(";", 2)[0];
    }

    /** Headers for a form POST from the site's own page, carrying the session cookie. */
    private HttpHeaders sameSitePost(String cookie) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set(HttpHeaders.COOKIE, cookie);
        headers.set(HttpHeaders.ORIGIN, "http://localhost:" + port);
        return headers;
    }

    private MultiValueMap<String, String> resumeTitleUpdate(String title) {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("operation", "update");
        body.add("table", "resume");
        body.add("idField", "resume_id");
        body.add("idValue", "1");
        body.add("field", "title");
        body.add("value", title);
        return body;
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
    void postAuthWithCorrectPasswordSetsSessionCookie() {
        ResponseEntity<Map> resp = signIn();

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals(true, resp.getBody().get("auth"), "The body says it worked but holds no token");
        assertNull(resp.getBody().get("error"));

        String setCookie = resp.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.startsWith("pv_session="), setCookie);
        assertTrue(setCookie.contains("HttpOnly"), setCookie);
        assertTrue(setCookie.contains("SameSite=Lax"), setCookie);
        assertTrue(setCookie.contains("Path=/"), setCookie);
        assertTrue(setCookie.contains("Max-Age=86400"), setCookie);
    }

    @Test
    void postAuthWithWrongPasswordSetsNoCookie() {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("password", "wrongpassword");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/auth"), new HttpEntity<>(body, headers), Map.class);

        assertNull(resp.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
    }

    // --- GET /api/authStatus ---

    @Test
    void authStatusIsTrueWithSessionCookie() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.COOKIE, getSessionCookie());
        ResponseEntity<Map> resp = restTemplate.exchange(url("/api/authStatus"), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertEquals(true, resp.getBody().get("authStatus"));
    }

    @Test
    void authStatusIsFalseWithoutCookie() {
        ResponseEntity<Map> resp = restTemplate.getForEntity(url("/api/authStatus"), Map.class);
        assertEquals(false, resp.getBody().get("authStatus"));
    }

    // --- Pages carry the signed-in flag, so a new tab shows admin controls ---

    @Test
    void servedPageSaysSignedInWhenCookieIsValid() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(java.util.List.of(MediaType.TEXT_HTML));
        headers.set(HttpHeaders.COOKIE, getSessionCookie());
        ResponseEntity<String> resp = restTemplate.exchange(url("/resume"), HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertTrue(resp.getBody().contains("\"signedIn\":true"), "Page should carry signedIn=true");
        assertTrue(resp.getHeaders().getCacheControl().contains("private"));
    }

    @Test
    void servedPageSaysSignedOutWithoutCookie() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(java.util.List.of(MediaType.TEXT_HTML));
        ResponseEntity<String> resp = restTemplate.exchange(url("/"), HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertTrue(resp.getBody().contains("\"signedIn\":false"), "Page should carry signedIn=false");
    }

    // --- POST /api/logout ---

    @Test
    void logoutEndsTheSessionAndClearsTheCookie() {
        String cookie = getSessionCookie();
        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/logout"),
                new HttpEntity<>(new LinkedMultiValueMap<String, String>(), sameSitePost(cookie)), Map.class);
        assertTrue(resp.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));

        ResponseEntity<Map> write = restTemplate.postForEntity(url("/api/resume"),
                new HttpEntity<>(resumeTitleUpdate("After logout"), sameSitePost(cookie)), Map.class);
        assertEquals("Unauthorized", write.getBody().get("error"));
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
    void postResumeWithSessionCookieUpdatesAndReturnsResume() {
        String cookie = getSessionCookie();

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/resume"),
                new HttpEntity<>(resumeTitleUpdate("Updated Engineer"), sameSitePost(cookie)), Map.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody().get("resume"));
    }

    @Test
    void postResumeFromAnotherSiteIsRejectedEvenWithCookie() {
        HttpHeaders headers = sameSitePost(getSessionCookie());
        headers.set(HttpHeaders.ORIGIN, "https://evil.example");

        ResponseEntity<String> resp = restTemplate.postForEntity(url("/api/resume"),
                new HttpEntity<>(resumeTitleUpdate("Cross-site edit"), headers), String.class);

        // Tests run in dev mode, where the CORS config turns away a foreign Origin with an empty
        // 403 before the controller runs. In production there's no CORS mapping, so the
        // controller's own Origin check answers "Unauthorized". Either way, nothing is saved.
        boolean blockedByCors = resp.getStatusCode() == HttpStatus.FORBIDDEN;
        boolean blockedByController = resp.getBody() != null && resp.getBody().contains("Unauthorized");
        assertTrue(blockedByCors || blockedByController,
                "Expected the edit to be rejected, got " + resp.getStatusCode() + ": " + resp.getBody());

        String resume = restTemplate.getForObject(url("/api/resume"), String.class);
        assertFalse(resume.contains("Cross-site edit"), "The rejected edit must not have been saved");
    }

    @Test
    void postResumeWithOldBearerHeaderIsRejected() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set(HttpHeaders.ORIGIN, "http://localhost:" + port);
        headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + com.Data.Auth.createNewBearerToken());

        ResponseEntity<Map> resp = restTemplate.postForEntity(url("/api/resume"),
                new HttpEntity<>(resumeTitleUpdate("Hacker"), headers), Map.class);

        assertEquals("Unauthorized", resp.getBody().get("error"));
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
