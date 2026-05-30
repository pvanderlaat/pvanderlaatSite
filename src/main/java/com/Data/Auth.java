package com.Data;

import java.util.Map;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class Auth {
    private static String bearerToken;
    private static LocalDateTime tokenGeneratedTime;
    private static int retryCount = 0;
    private static final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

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
    
    public static String createNewBearerToken() {
        String charset = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*";
        SecureRandom random = new SecureRandom();
        StringBuilder token = new StringBuilder();
        
        for (int i = 0; i < 12; i++) {
            token.append(charset.charAt(random.nextInt(charset.length())));
        }
        
        bearerToken = token.toString();
        tokenGeneratedTime = LocalDateTime.now();
        
        return bearerToken;
    }
    
    public static boolean verifyBearerToken(String token) {
        if (token == null || bearerToken == null || tokenGeneratedTime == null) {
            return false;
        }
        
        if (!token.equals(bearerToken)) {
            return false;
        }
        
        LocalDateTime expirationTime = tokenGeneratedTime.plusMinutes(5);
        return LocalDateTime.now().isBefore(expirationTime);
    }
}
