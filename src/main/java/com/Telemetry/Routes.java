package com.Telemetry;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The site's client routes. Beacon paths that match none of them are stored as "(other)".
 * Keep in step with App.tsx and ClientForwardController.
 */
public final class Routes {
    public static final String OTHER = "(other)";

    private static final List<Pattern> KNOWN = List.of(
        Pattern.compile("^/$"),
        Pattern.compile("^/home$"),
        Pattern.compile("^/resume$"),
        Pattern.compile("^/projects$"),
        Pattern.compile("^/projects/\\d{1,9}$"),
        Pattern.compile("^/auth$"),
        Pattern.compile("^/spin$"),
        Pattern.compile("^/stats$"),
        Pattern.compile("^/admin/telemetry$"));

    private Routes() { }

    /** Strips query, fragment and a trailing slash; returns the path, or "(other)" if unknown. */
    public static String normalize(String rawPath) {
        if (rawPath == null || rawPath.isEmpty() || rawPath.length() > 256) return OTHER;
        String p = rawPath;
        int cut = indexOfAny(p, '?', '#');
        if (cut >= 0) p = p.substring(0, cut);
        if (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        for (Pattern known : KNOWN) {
            if (known.matcher(p).matches()) return p;
        }
        return OTHER;
    }

    private static int indexOfAny(String s, char a, char b) {
        int i = s.indexOf(a), j = s.indexOf(b);
        if (i < 0) return j;
        if (j < 0) return i;
        return Math.min(i, j);
    }
}
