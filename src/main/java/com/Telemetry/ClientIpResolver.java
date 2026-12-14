package com.Telemetry;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

/**
 * Client IP (telemetry design, "Client IP"): CF-Connecting-IP is used only when the TCP peer
 * is trusted, meaning loopback or the Docker bridge gateway (read from /proc/net/route; on a
 * machine without it, such as a Mac in dev, only loopback is trusted). Otherwise the peer
 * address is used and the event is flagged through its ip_source.
 */
@Component
public class ClientIpResolver {
    /** Where the IP came from: Cloudflare's header, a trusted peer without the header (dev), or an untrusted peer. */
    public static final String SOURCE_CLOUDFLARE = "cloudflare";
    public static final String SOURCE_PEER = "peer";
    public static final String SOURCE_UNTRUSTED_PEER = "untrusted_peer";

    public record ResolvedIp(String ip, String source) { }

    private final Optional<String> dockerGateway;

    @Autowired
    public ClientIpResolver() {
        this(Paths.get("/proc/net/route"));
    }

    public ClientIpResolver(Path procNetRoute) {
        this.dockerGateway = readDefaultGateway(procNetRoute);
    }

    public Optional<String> getDockerGateway() {
        return dockerGateway;
    }

    public ResolvedIp resolve(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        boolean trusted = isTrustedPeer(peer);
        String cfIp = request.getHeader("CF-Connecting-IP");
        if (cfIp != null) cfIp = cfIp.trim();
        if (trusted && Hashing.isIpLiteral(cfIp)) return new ResolvedIp(cfIp, SOURCE_CLOUDFLARE);
        return new ResolvedIp(peer, trusted ? SOURCE_PEER : SOURCE_UNTRUSTED_PEER);
    }

    boolean isTrustedPeer(String peer) {
        if (!Hashing.isIpLiteral(peer)) return false;
        try {
            if (InetAddress.getByName(peer).isLoopbackAddress()) return true;
        } catch (UnknownHostException e) {
            return false;
        }
        return dockerGateway.map(peer::equals).orElse(false);
    }

    /** Parses the default route's gateway (little-endian hex) from a /proc/net/route file. */
    static Optional<String> readDefaultGateway(Path procNetRoute) {
        try {
            if (!Files.isReadable(procNetRoute)) return Optional.empty();
            List<String> lines = Files.readAllLines(procNetRoute);
            for (String line : lines.subList(Math.min(1, lines.size()), lines.size())) {
                String[] f = line.trim().split("\\s+");
                if (f.length < 3 || !f[1].equals("00000000")) continue;
                long g = Long.parseLong(f[2], 16);
                if (g == 0) continue;
                return Optional.of((g & 0xff) + "." + ((g >> 8) & 0xff) + "." + ((g >> 16) & 0xff) + "." + ((g >> 24) & 0xff));
            }
        } catch (IOException | RuntimeException e) {
            // Not on Linux or unreadable: trust loopback only.
        }
        return Optional.empty();
    }
}
