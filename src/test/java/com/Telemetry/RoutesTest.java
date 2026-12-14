package com.Telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoutesTest {
    @Test
    void knownRoutesAreKept() {
        for (String p : new String[] {"/", "/home", "/resume", "/projects", "/projects/12", "/auth", "/spin", "/stats", "/admin/telemetry"}) {
            assertEquals(p, Routes.normalize(p));
        }
    }

    @Test
    void everythingElseIsOther() {
        for (String p : new String[] {"/.env", "/projects/abc", "/api/projects", "", "projects", "/admin"}) {
            assertEquals("(other)", Routes.normalize(p), p);
        }
        assertEquals("(other)", Routes.normalize(null));
        assertEquals("(other)", Routes.normalize("/" + "a".repeat(300)));
    }

    @Test
    void stripsQueryFragmentAndTrailingSlash() {
        assertEquals("/projects", Routes.normalize("/projects/?sort=new#top"));
        assertEquals("/stats", Routes.normalize("/stats#x"));
    }
}
