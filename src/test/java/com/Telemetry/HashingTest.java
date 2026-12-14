package com.Telemetry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashingTest {
    private static final byte[] SALT_A = "a-salt-of-some-length-32-bytes!!".getBytes();
    private static final byte[] SALT_B = "another-salt-of-32-bytes-length!".getBytes();

    @Test
    void hashesAre16LowercaseHexCharacters() {
        String h = Hashing.ipHash(SALT_A, "203.0.113.7");
        assertTrue(h.matches("^[0-9a-f]{16}$"), h);
    }

    @Test
    void hashesAreDeterministicPerSaltAndChangeWithTheSalt() {
        assertEquals(Hashing.ipHash(SALT_A, "203.0.113.7"), Hashing.ipHash(SALT_A, "203.0.113.7"));
        assertNotEquals(Hashing.ipHash(SALT_A, "203.0.113.7"), Hashing.ipHash(SALT_B, "203.0.113.7"));
    }

    @Test
    void hashNeverContainsTheRawIp() {
        assertFalse(Hashing.ipHash(SALT_A, "203.0.113.7").contains("203"));
    }

    @Test
    void netHashGroupsAnIpv4Slash24() {
        assertEquals("203.0.113.0/24", Hashing.networkPrefix("203.0.113.7"));
        assertEquals(Hashing.netHash(SALT_A, "203.0.113.7"), Hashing.netHash(SALT_A, "203.0.113.200"));
        assertNotEquals(Hashing.netHash(SALT_A, "203.0.113.7"), Hashing.netHash(SALT_A, "203.0.114.7"));
    }

    @Test
    void netHashGroupsAnIpv6Slash48() {
        assertEquals("2001:db8:abcd::/48", Hashing.networkPrefix("2001:db8:abcd:12::1"));
        assertEquals(Hashing.netHash(SALT_A, "2001:db8:abcd:12::1"), Hashing.netHash(SALT_A, "2001:db8:abcd:ffff::9"));
        assertNotEquals(Hashing.netHash(SALT_A, "2001:db8:abcd::1"), Hashing.netHash(SALT_A, "2001:db8:abce::1"));
    }

    @Test
    void visitorHashSeparatesPeopleSharingAnIp() {
        assertNotEquals(Hashing.visitorHash(SALT_A, "203.0.113.7", "Firefox"), Hashing.visitorHash(SALT_A, "203.0.113.7", "Chrome"));
        assertEquals(Hashing.visitorHash(SALT_A, "203.0.113.7", "Chrome"), Hashing.visitorHash(SALT_A, "203.0.113.7", "Chrome"));
    }

    @Test
    void onlyIpLiteralsAreParsed() {
        assertTrue(Hashing.isIpLiteral("10.0.0.1"));
        assertTrue(Hashing.isIpLiteral("::1"));
        assertFalse(Hashing.isIpLiteral("example.com"));
        assertFalse(Hashing.isIpLiteral(null));
        assertEquals("example.com", Hashing.networkPrefix("example.com"));
    }
}
