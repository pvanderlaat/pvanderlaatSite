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
    void tokenIsExactly12Characters() {
        String token = Auth.createNewBearerToken();
        assertEquals(12, token.length());
    }

    @Test
    void tokenContainsOnlyValidCharacters() {
        String validChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*";
        String token = Auth.createNewBearerToken();
        for (char c : token.toCharArray()) {
            assertTrue(validChars.indexOf(c) >= 0, "Unexpected character in token: " + c);
        }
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
    void verifyReturnsFalseForExpiredToken() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenGeneratedTime", LocalDateTime.now().minusMinutes(6));
        assertFalse(Auth.verifyBearerToken(token));
    }

    @Test
    void verifyReturnsTrueForTokenJustWithinExpiryWindow() throws Exception {
        String token = Auth.createNewBearerToken();
        setField("tokenGeneratedTime", LocalDateTime.now().minusMinutes(4));
        assertTrue(Auth.verifyBearerToken(token));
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
