package com.erp.workflow.automation.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class SsrfSafeHttpClientP0Test {

    private SsrfValidator validator;
    private SsrfSafeHttpClient safeClient;

    @BeforeEach
    void setUp() {
        validator = new SsrfValidator();
        safeClient = new SsrfSafeHttpClient(validator);
    }

    @Test
    @DisplayName("SEC-04: Block IPv4 loopback, RFC 1918, cloud metadata, and carrier-grade NAT")
    void testBlockIpv4ForbiddenAddresses() throws Exception {
        String[] forbiddenIps = {
                "127.0.0.1",
                "127.0.0.2",
                "10.0.0.1",
                "10.255.255.255",
                "172.16.0.1",
                "172.31.255.255",
                "192.168.1.1",
                "169.254.169.254", // Cloud metadata
                "169.254.1.1",     // Link local
                "100.100.100.200", // Alibaba metadata
                "100.64.0.1",      // Carrier-Grade NAT
                "198.18.0.1",      // Benchmark network
                "0.0.0.0",
                "240.0.0.1"        // Reserved
        };

        for (String ip : forbiddenIps) {
            InetAddress addr = InetAddress.getByName(ip);
            SsrfProtectionException ex = assertThrows(SsrfProtectionException.class, () ->
                    validator.validateIpAddress(addr, ip));
            assertNotNull(ex.getMessage());
        }
    }

    @Test
    @DisplayName("SEC-04: Block IPv6 loopback, link-local, ULA, multicast, and IPv4-mapped IPv6")
    void testBlockIpv6ForbiddenAddresses() throws Exception {
        String[] forbiddenIps = {
                "::1",                 // Loopback
                "::",                  // Unspecified
                "fe80::1",             // Link-local
                "fc00::1",             // Unique Local Address (ULA)
                "fd12:3456:789a::1",   // ULA
                "ff02::1",             // Multicast
                "::ffff:127.0.0.1",    // IPv4-mapped loopback
                "::ffff:169.254.169.254", // IPv4-mapped cloud metadata
                "::ffff:10.0.0.1",     // IPv4-mapped private
                "::ffff:192.168.0.1"   // IPv4-mapped private
        };

        for (String ip : forbiddenIps) {
            InetAddress addr = InetAddress.getByName(ip);
            SsrfProtectionException ex = assertThrows(SsrfProtectionException.class, () ->
                    validator.validateIpAddress(addr, ip));
            assertNotNull(ex.getMessage());
        }
    }

    @Test
    @DisplayName("SEC-04: Disallow non-HTTP protocols (file, ftp, gopher, ldap)")
    void testDisallowNonHttpSchemes() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("file:///etc/passwd"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("ftp://ftp.example.com"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("gopher://127.0.0.1:70"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("ldap://localhost:389/dc=example"));
    }

    @Test
    @DisplayName("SEC-04: SsrfSafeHttpClient aborts request when connecting to forbidden IP")
    void testClientBlocksForbiddenIpDirectly() {
        SsrfSafeHttpClient.SsrfHttpRequest request = SsrfSafeHttpClient.SsrfHttpRequest.builder()
                .url("http://127.0.0.1:8080/internal/api")
                .method("GET")
                .build();

        assertThrows(SsrfProtectionException.class, () -> safeClient.execute(request));
    }

    @Test
    @DisplayName("SEC-04: SsrfSafeHttpClient aborts request when connecting to metadata IP")
    void testClientBlocksMetadataIp() {
        SsrfSafeHttpClient.SsrfHttpRequest request = SsrfSafeHttpClient.SsrfHttpRequest.builder()
                .url("http://169.254.169.254/latest/meta-data/")
                .method("GET")
                .build();

        assertThrows(SsrfProtectionException.class, () -> safeClient.execute(request));
    }

    @Test
    @DisplayName("SEC-04: Automatic redirects are disabled by default (followRedirects=false)")
    void testDefaultRedirectPolicyIsNever() {
        SsrfSafeHttpClient.SsrfHttpRequest request = SsrfSafeHttpClient.SsrfHttpRequest.builder()
                .url("http://example.com/redirect")
                .build();

        assertFalse(request.isFollowRedirects(), "Automatic redirects must default to false (Redirect.NEVER)");
    }
}
