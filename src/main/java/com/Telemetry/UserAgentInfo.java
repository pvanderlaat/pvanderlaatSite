package com.Telemetry;

import java.util.regex.Pattern;

/**
 * Coarse user-agent parsing (telemetry design, "Device" and "Bot flag"): browser family,
 * OS family, device class, and whether it looks like a crawler or headless browser.
 * The raw user agent itself is not stored on web events.
 */
public record UserAgentInfo(String browser, String os, String deviceClass, boolean bot) {

    private static final Pattern BOT = Pattern.compile(
        "(?i)bot|crawl|spider|slurp|archiver|facebookexternalhit|embedly|whatsapp|curl/|wget|"
        + "python|java/|go-http|httpclient|okhttp|axios|node-fetch|libwww|scrapy|headless|"
        + "phantomjs|puppeteer|playwright|selenium|lighthouse|pingdom|uptimerobot|feedfetcher|"
        + "mediapartners|preview");

    public static UserAgentInfo parse(String ua) {
        if (ua == null || ua.isBlank()) return new UserAgentInfo("Other", "Other", "other", true);
        return new UserAgentInfo(browser(ua), os(ua), deviceClass(ua), BOT.matcher(ua).find());
    }

    /** Bot flag for a request: a bot user agent, or no Accept-Language header. */
    public static boolean isBot(UserAgentInfo info, String acceptLanguage) {
        return info.bot() || acceptLanguage == null || acceptLanguage.isBlank();
    }

    private static String browser(String ua) {
        if (ua.contains("Edg/") || ua.contains("EdgiOS") || ua.contains("EdgA/")) return "Edge";
        if (ua.contains("OPR/") || ua.contains("Opera")) return "Opera";
        if (ua.contains("SamsungBrowser")) return "Samsung Internet";
        if (ua.contains("Firefox/") || ua.contains("FxiOS")) return "Firefox";
        if (ua.contains("CriOS") || ua.contains("Chrome/") || ua.contains("Chromium")) return "Chrome";
        if (ua.contains("Safari/") && ua.contains("Version/")) return "Safari";
        return "Other";
    }

    private static String os(String ua) {
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("iPhone") || ua.contains("iPod")) return "iOS";
        if (ua.contains("iPad")) return "iPadOS";
        if (ua.contains("Android")) return "Android";
        if (ua.contains("CrOS")) return "ChromeOS";
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("Linux")) return "Linux";
        return "Other";
    }

    private static String deviceClass(String ua) {
        if (ua.contains("iPad") || ua.contains("Tablet")
                || (ua.contains("Android") && !ua.contains("Mobile"))) return "tablet";
        if (ua.contains("Mobi") || ua.contains("iPhone") || ua.contains("iPod")) return "mobile";
        return "desktop";
    }
}
