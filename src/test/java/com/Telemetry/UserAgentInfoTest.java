package com.Telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserAgentInfoTest {
    static final String CHROME_MAC = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final String SAFARI_IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1";
    static final String FIREFOX_WIN = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0";
    static final String EDGE_WIN = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";
    static final String ANDROID_TABLET = "Mozilla/5.0 (Linux; Android 14; SM-X710) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final String ANDROID_PHONE = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    static final String GOOGLEBOT = "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)";
    static final String HEADLESS = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) HeadlessChrome/131.0.0.0 Safari/537.36";

    @Test
    void parsesCommonBrowsers() {
        assertEquals(new UserAgentInfo("Chrome", "macOS", "desktop", false), UserAgentInfo.parse(CHROME_MAC));
        assertEquals(new UserAgentInfo("Safari", "iOS", "mobile", false), UserAgentInfo.parse(SAFARI_IPHONE));
        assertEquals(new UserAgentInfo("Firefox", "Windows", "desktop", false), UserAgentInfo.parse(FIREFOX_WIN));
        assertEquals("Edge", UserAgentInfo.parse(EDGE_WIN).browser());
        assertEquals("tablet", UserAgentInfo.parse(ANDROID_TABLET).deviceClass());
        assertEquals("mobile", UserAgentInfo.parse(ANDROID_PHONE).deviceClass());
        assertEquals("Android", UserAgentInfo.parse(ANDROID_PHONE).os());
    }

    @Test
    void flagsCrawlersHeadlessBrowsersAndEmptyAgents() {
        assertTrue(UserAgentInfo.parse(GOOGLEBOT).bot());
        assertTrue(UserAgentInfo.parse(HEADLESS).bot());
        assertTrue(UserAgentInfo.parse("curl/8.4.0").bot());
        assertTrue(UserAgentInfo.parse(null).bot());
        assertTrue(UserAgentInfo.parse("").bot());
        assertFalse(UserAgentInfo.parse(CHROME_MAC).bot());
    }

    @Test
    void missingAcceptLanguageMarksABot() {
        UserAgentInfo human = UserAgentInfo.parse(CHROME_MAC);
        assertFalse(UserAgentInfo.isBot(human, "en-US,en;q=0.9"));
        assertTrue(UserAgentInfo.isBot(human, null));
        assertTrue(UserAgentInfo.isBot(human, " "));
    }
}
