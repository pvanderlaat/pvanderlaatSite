package com.Telemetry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClientIpResolverTest {
    @TempDir Path tmp;

    private ClientIpResolver resolverWithGateway() throws Exception {
        Path route = tmp.resolve("route");
        Files.writeString(route,
            "Iface\tDestination\tGateway \tFlags\tRefCnt\tUse\tMetric\tMask\t\tMTU\tWindow\tIRTT\n"
            + "eth0\t00000000\t010011AC\t0003\t0\t0\t0\t00000000\t0\t0\t0\n"
            + "eth0\t000011AC\t00000000\t0001\t0\t0\t0\t0000FFFF\t0\t0\t0\n");
        return new ClientIpResolver(route);
    }

    private static MockHttpServletRequest request(String peer, String cfIp) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr(peer);
        if (cfIp != null) r.addHeader("CF-Connecting-IP", cfIp);
        return r;
    }

    @Test
    void readsTheDockerBridgeGatewayFromProcNetRoute() throws Exception {
        assertEquals(Optional.of("172.17.0.1"), resolverWithGateway().getDockerGateway());
    }

    @Test
    void noProcNetRouteMeansOnlyLoopbackIsTrusted() {
        ClientIpResolver r = new ClientIpResolver(tmp.resolve("missing"));
        assertEquals(Optional.empty(), r.getDockerGateway());
        assertEquals(new ClientIpResolver.ResolvedIp("203.0.113.9", "cloudflare"), r.resolve(request("127.0.0.1", "203.0.113.9")));
        assertEquals("untrusted_peer", r.resolve(request("172.17.0.1", "203.0.113.9")).source());
    }

    @Test
    void usesCloudflareHeaderFromTrustedPeers() throws Exception {
        ClientIpResolver r = resolverWithGateway();
        assertEquals(new ClientIpResolver.ResolvedIp("203.0.113.9", "cloudflare"), r.resolve(request("172.17.0.1", "203.0.113.9")));
        assertEquals(new ClientIpResolver.ResolvedIp("2001:db8::5", "cloudflare"), r.resolve(request("::1", "2001:db8::5")));
    }

    @Test
    void ignoresSpoofedHeaderFromTheLanAndFlagsIt() throws Exception {
        assertEquals(new ClientIpResolver.ResolvedIp("192.168.1.50", "untrusted_peer"),
            resolverWithGateway().resolve(request("192.168.1.50", "1.2.3.4")));
    }

    @Test
    void trustedPeerWithoutHeaderUsesThePeer() throws Exception {
        // Local dev: no Cloudflare in front.
        assertEquals(new ClientIpResolver.ResolvedIp("127.0.0.1", "peer"), resolverWithGateway().resolve(request("127.0.0.1", null)));
    }

    @Test
    void rejectsANonIpHeaderValue() throws Exception {
        assertEquals("peer", resolverWithGateway().resolve(request("127.0.0.1", "evil.example.com")).source());
    }
}
