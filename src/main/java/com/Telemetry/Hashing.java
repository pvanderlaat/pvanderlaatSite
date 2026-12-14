package com.Telemetry;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Identity hashes (telemetry design, "Hashes"): HMAC-SHA256 with the month's salt, cut to
 * 16 hex characters.
 */
public final class Hashing {
    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:.]{2,45}$");

    private Hashing() { }

    public static String hmac16(byte[] salt, String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(salt, "HmacSHA256"));
            byte[] digest = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    public static String ipHash(byte[] salt, String ip) {
        return hmac16(salt, ip);
    }

    /** Hash of the /24 (IPv4) or /48 (IPv6) network the address belongs to. */
    public static String netHash(byte[] salt, String ip) {
        return hmac16(salt, networkPrefix(ip));
    }

    public static String visitorHash(byte[] salt, String ip, String userAgent) {
        return hmac16(salt, ip + "\n" + (userAgent == null ? "" : userAgent));
    }

    /** True if s is an IPv4 or IPv6 literal (so parsing it never triggers a DNS lookup). */
    public static boolean isIpLiteral(String s) {
        if (s == null) return false;
        if (IPV4.matcher(s).matches()) return true;
        return s.contains(":") && IPV6.matcher(s).matches();
    }

    /** "a.b.c.0/24" for IPv4, "x:x:x::/48" for IPv6; the input itself if it isn't an IP literal. */
    public static String networkPrefix(String ip) {
        if (!isIpLiteral(ip)) return ip;
        try {
            byte[] b = InetAddress.getByName(ip).getAddress();
            if (b.length == 4) {
                return (b[0] & 0xff) + "." + (b[1] & 0xff) + "." + (b[2] & 0xff) + ".0/24";
            }
            return String.format("%x:%x:%x::/48",
                ((b[0] & 0xff) << 8) | (b[1] & 0xff),
                ((b[2] & 0xff) << 8) | (b[3] & 0xff),
                ((b[4] & 0xff) << 8) | (b[5] & 0xff));
        } catch (UnknownHostException e) {
            return ip;
        }
    }
}
