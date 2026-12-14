package com.Telemetry;

import java.security.SecureRandom;

/** Minimal ULID generator: 48-bit millisecond timestamp plus 80 random bits, Crockford base32. */
public final class Ulid {
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private Ulid() { }

    public static String next(long timeMs) {
        char[] out = new char[26];
        long t = timeMs;
        for (int i = 9; i >= 0; i--) {
            out[i] = ALPHABET[(int) (t & 31)];
            t >>>= 5;
        }
        byte[] rand = new byte[10];
        RANDOM.nextBytes(rand);
        // 80 random bits -> 16 base32 characters.
        long hi = 0;
        for (int i = 0; i < 5; i++) hi = (hi << 8) | (rand[i] & 0xff);
        long lo = 0;
        for (int i = 5; i < 10; i++) lo = (lo << 8) | (rand[i] & 0xff);
        for (int i = 17; i >= 10; i--) { out[i] = ALPHABET[(int) (hi & 31)]; hi >>>= 5; }
        for (int i = 25; i >= 18; i--) { out[i] = ALPHABET[(int) (lo & 31)]; lo >>>= 5; }
        return new String(out);
    }
}
