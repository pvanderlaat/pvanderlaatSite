package com.Data;

import com.Application;
import com.Telemetry.IngestController;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;

/**
 * Carries the admin session token in a cookie, so every tab of the site is signed in, not just
 * the one where the password was typed.
 *
 * - HttpOnly: page scripts can't read the token.
 * - SameSite=Lax: the browser won't send it on another site's POSTs (no CSRF), but still sends
 *   it when you follow a link to this site, so you arrive signed in.
 * - Secure outside dev (dev runs on plain http://localhost).
 */
public final class AuthCookie {
    public static final String NAME = "pv_session";

    private AuthCookie() { }

    /** The session token from the request's cookie, or null. */
    public static String tokenFrom(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (NAME.equals(c.getName())) return c.getValue();
        }
        return null;
    }

    /** True if the request carries a valid, unexpired session. */
    public static boolean isSignedIn(HttpServletRequest request) {
        return Auth.verifyBearerToken(tokenFrom(request));
    }

    /**
     * For requests that change data: signed in, and sent from this site's own pages. The Origin
     * check backs up SameSite in browsers that don't enforce it.
     */
    public static boolean canWrite(HttpServletRequest request) {
        return isSignedIn(request) && IngestController.originAllowed(request);
    }

    /** Set-Cookie value that stores a new session token. */
    public static String create(String token) {
        return base(token).maxAge(Auth.MAX_LIFETIME).build().toString();
    }

    /** Set-Cookie value that deletes the session cookie. */
    public static String cleared() {
        return base("").maxAge(0).build().toString();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(!Application.isDev)
                .sameSite("Lax")
                .path("/");
    }
}
