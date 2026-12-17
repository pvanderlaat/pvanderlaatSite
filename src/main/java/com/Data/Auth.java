package com.Data;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Single-admin session. Signing in creates one random token that the server keeps in memory and
 * the browser keeps in an HttpOnly cookie (see AuthCookie). Signing in again, or a restart,
 * replaces it, so only the newest sign-in is valid.
 *
 * A token stays valid while it keeps being used: it expires after IDLE_TIMEOUT without a
 * request, and after MAX_LIFETIME no matter what.
 */
public class Auth {
    public static final Duration IDLE_TIMEOUT = Duration.ofHours(2);
    public static final Duration MAX_LIFETIME = Duration.ofHours(24);

    private static String bearerToken;
    private static LocalDateTime tokenGeneratedTime;
    private static LocalDateTime tokenLastUsedTime;
    private static int retryCount = 0;
    private static final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private static final SecureRandom random = new SecureRandom();

    public static boolean isValidPassWord(String password) {
        retryCount++;
        // If someone has attempted a password more than 10 times, block further attempts. Hard restart of the application required.
        if (retryCount > 10) {
            return false;
        }
        String storedHash = (String) Auth.getAuthPassword().get("password");
        boolean res = encoder.matches(password, storedHash);
        if (res) {
            retryCount = 0;
        }
        return res;
    }

    public static Map<String, Object> getAuthPassword() {
        return Database.getSqlQueryForSingleRow("SELECT password FROM auth;");
    }

    /** Creates a new session token (256 random bits, URL- and cookie-safe), replacing any old one. */
    public static synchronized String createNewBearerToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        bearerToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenGeneratedTime = LocalDateTime.now();
        tokenLastUsedTime = tokenGeneratedTime;
        return bearerToken;
    }

    /** True if the token is the current one and hasn't expired. A valid check counts as use. */
    public static synchronized boolean verifyBearerToken(String token) {
        if (token == null || bearerToken == null || tokenGeneratedTime == null || tokenLastUsedTime == null) {
            return false;
        }

        if (!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), bearerToken.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now();
        if (!now.isBefore(tokenGeneratedTime.plus(MAX_LIFETIME)) || !now.isBefore(tokenLastUsedTime.plus(IDLE_TIMEOUT))) {
            clearToken();
            return false;
        }

        tokenLastUsedTime = now;
        return true;
    }

    /** Signs out: the current token stops working. */
    public static synchronized void clearToken() {
        bearerToken = null;
        tokenGeneratedTime = null;
        tokenLastUsedTime = null;
    }
}
