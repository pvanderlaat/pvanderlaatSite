package com;

import com.Data.Auth;
import com.Data.Database;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

class AuthTest {

    private static String secretHash;

    @BeforeAll
    static void generateHashes() {
        secretHash = new BCryptPasswordEncoder().encode("secret");
    }

    @BeforeEach
    void resetAuthState() throws Exception {
        setField("retryCount", 0);
        setField("bearerToken", null);
        setField("tokenGeneratedTime", null);
        setField("tokenLastUsedTime", null);
    }

    private void setField(String name, Object value) throws Exception {
        Field field = Auth.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private Object getField(String name) throws Exception {
        Field field = Auth.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    // --- createNewBearerToken ---

    @Test
    void tokenIs256BitsOfUrlSafeBase64() {
        String token = Auth.createNewBearerToken();
        assertEquals(43, token.length());
        assertTrue(token.matches("[A-Za-z0-9_-]+"), "Token must be safe in a cookie: " + token);
    }

    @Test
    void consecutiveTokensAreDifferent() {
        String t1 = Auth.createNewBearerToken();
        String t2 = Auth.createNewBearerToken();
        assertNotEquals(t1, t2);
    }

    // --- verifyBearerToken ---

    @Test
    void verifyReturnsTrueForValidFreshToken() {
        String token = Auth.createNewBearerToken();
        assertTrue(Auth.verifyBearerToken(token));
    }

    @Test
    void verifyReturnsFalseForNullToken() {
        Auth.createNewBearerToken();
        assertFalse(Auth.verifyBearerToken(null));
    }

    @Test
    void verifyReturnsFalseForWrongToken() {
        Auth.createNewBearerToken();
        assertFalse(Auth.verifyBearerToken("completely-wrong-token"));
    }

    @Test
    void verifyReturnsFalseWhenNoTokenHasBeenCreated() {
        assertFalse(Auth.verifyBearerToken("anytoken"));
    }

    @Test
    void verifyReturnsFalseAfterIdleTimeout() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenLastUsedTime", LocalDateTime.now().minus(Auth.IDLE_TIMEOUT).minusMinutes(1));
        assertFalse(Auth.verifyBearerToken(token));
    }

    @Test
    void verifyReturnsTrueWithinIdleTimeoutAndCountsAsUse() throws Exception {
        String token = Auth.createNewBearerToken();
        LocalDateTime lastUsed = LocalDateTime.now().minus(Auth.IDLE_TIMEOUT).plusMinutes(5);
        setField("tokenLastUsedTime", lastUsed);
        assertTrue(Auth.verifyBearerToken(token));
        assertTrue(((LocalDateTime) getField("tokenLastUsedTime")).isAfter(lastUsed));
    }

    @Test
    void tokenStaysValidWhileInUseLongerThanFiveMinutes() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenGeneratedTime", LocalDateTime.now().minusHours(3));
        setField("tokenLastUsedTime", LocalDateTime.now().minusMinutes(10));
        assertTrue(Auth.verifyBearerToken(token));
    }

    @Test
    void verifyReturnsFalseAfterMaxLifetimeEvenIfRecentlyUsed() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenGeneratedTime", LocalDateTime.now().minus(Auth.MAX_LIFETIME).minusMinutes(1));
        setField("tokenLastUsedTime", LocalDateTime.now());
        assertFalse(Auth.verifyBearerToken(token));
    }

    @Test
    void expiredTokenIsCleared() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenLastUsedTime", LocalDateTime.now().minus(Auth.IDLE_TIMEOUT).minusMinutes(1));
        Auth.verifyBearerToken(token);
        assertNull(getField("bearerToken"));
    }

    @Test
    void clearTokenSignsOut() {
        String token = Auth.createNewBearerToken();
        Auth.clearToken();
        assertFalse(Auth.verifyBearerToken(token));
    }

    @Test
    void newSignInReplacesOldToken() {
        String old = Auth.createNewBearerToken();
        String current = Auth.createNewBearerToken();
        assertFalse(Auth.verifyBearerToken(old));
        assertTrue(Auth.verifyBearerToken(current));
    }

    // --- isValidPassWord ---

    @Test
    void isValidPasswordReturnsTrueForCorrectPassword() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.getSqlQueryForSingleRow(anyString()))
                    .thenReturn(Map.of("password", secretHash));
            assertTrue(Auth.isValidPassWord("secret"));
        }
    }

    @Test
    void isValidPasswordReturnsFalseForWrongPassword() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.getSqlQueryForSingleRow(anyString()))
                    .thenReturn(Map.of("password", secretHash));
            assertFalse(Auth.isValidPassWord("wrong"));
        }
    }

    @Test
    void isValidPasswordResetsRetryCountOnSuccess() throws Exception {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.getSqlQueryForSingleRow(anyString()))
                    .thenReturn(Map.of("password", secretHash));
            Auth.isValidPassWord("wrong");
            Auth.isValidPassWord("wrong");
            Auth.isValidPassWord("secret");
            assertEquals(0, getField("retryCount"));
        }
    }

    @Test
    void isValidPasswordBlocksAfterTenFailedAttempts() {
        try (MockedStatic<Database> db = mockStatic(Database.class)) {
            db.when(() -> Database.getSqlQueryForSingleRow(anyString()))
                    .thenReturn(Map.of("password", secretHash));
            for (int i = 0; i < 10; i++) {
                Auth.isValidPassWord("wrong");
            }
            assertFalse(Auth.isValidPassWord("secret"), "Should be locked out after 10 failed attempts");
        }
    }
}
