package com.erp.workflow.automation.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Set;

/**
 * Enterprise Server-Side Request Forgery (SSRF) Defense Guard.
 * Protects HTTP connectors, webhooks, and external integrations from accessing:
 * - Localhost / Loopback interfaces (127.0.0.0/8, ::1)
 * - Private RFC 1918 networks (10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16)
 * - Link-local addresses (169.254.0.0/16, fe80::/10)
 * - Cloud provider metadata endpoints (169.254.169.254, 100.100.100.200)
 * - Internal container / docker networks
 * - Non-HTTP schemes (file://, ftp://, gopher://, jar://, ldap://)
 */
@Component
@Slf4j
public class SsrfValidator {

    @Value("${app.automation.ssrf.allow-internal:false}")
    private boolean allowInternal;

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private static final Set<String> FORBIDDEN_METADATA_HOSTS = Set.of(
            "169.254.169.254",
            "metadata.google.internal",
            "metadata",
            "100.100.100.200"
    );

    /**
     * Validates a target URL against SSRF policy.
     *
     * @param urlString Full URL string to validate
     * @return Validated URI if safe
     * @throws SsrfProtectionException if URL violates SSRF defense rules
     */
    public URI validateUrl(String urlString) {
        if (!StringUtils.hasText(urlString)) {
            throw new SsrfProtectionException("Target URL cannot be empty");
        }

        URI uri;
        try {
            uri = URI.create(urlString.trim());
        } catch (Exception ex) {
            throw new SsrfProtectionException("Malformed URL: " + urlString, ex);
        }

        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase())) {
            throw new SsrfProtectionException("Unsupported URL protocol: '" + scheme + "'. Only HTTP and HTTPS are permitted.");
        }

        String host = uri.getHost();
        if (!StringUtils.hasText(host)) {
            throw new SsrfProtectionException("Target URL must contain a valid hostname");
        }

        // Check explicit metadata hostnames before DNS resolution
        if (FORBIDDEN_METADATA_HOSTS.contains(host.toLowerCase())) {
            throw new SsrfProtectionException("Access to cloud metadata service is strictly forbidden (SSRF defense)");
        }

        if (allowInternal) {
            return uri;
        }

        // DNS Resolution and IP Validation
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException ex) {
            throw new SsrfProtectionException("Could not resolve hostname: " + host, ex);
        }

        for (InetAddress address : addresses) {
            validateIpAddress(address, host);
        }

        return uri;
    }

    /**
     * Inspects a resolved IP address against forbidden subnets and loopback addresses.
     */
    public void validateIpAddress(InetAddress address, String host) {
        // 1. Loopback addresses (127.0.0.1, ::1)
        if (address.isLoopbackAddress()) {
            throw new SsrfProtectionException("Access to loopback address is forbidden (SSRF defense): " + host + " -> " + address.getHostAddress());
        }

        // 2. Any local / wildcard addresses (0.0.0.0, ::)
        if (address.isAnyLocalAddress()) {
            throw new SsrfProtectionException("Access to wildcard address is forbidden (SSRF defense): " + host + " -> " + address.getHostAddress());
        }

        // 3. Link-local addresses (169.254.0.0/16, fe80::/10)
        if (address.isLinkLocalAddress()) {
            throw new SsrfProtectionException("Access to link-local address is forbidden (SSRF defense): " + host + " -> " + address.getHostAddress());
        }

        // 4. Site-local / RFC 1918 private addresses (10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16)
        if (address.isSiteLocalAddress()) {
            throw new SsrfProtectionException("Access to private network address is forbidden (SSRF defense): " + host + " -> " + address.getHostAddress());
        }

        // 5. Multicast addresses
        if (address.isMulticastAddress()) {
            throw new SsrfProtectionException("Access to multicast address is forbidden (SSRF defense): " + host + " -> " + address.getHostAddress());
        }

        // 6. Explicit check for AWS/GCP/Azure/Alibaba Cloud Metadata IP and Reserved Ranges
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            int b2 = bytes[2] & 0xFF;
            int b3 = bytes[3] & 0xFF;

            // 169.254.169.254 (Instance Metadata)
            if (b0 == 169 && b1 == 254 && b2 == 169 && b3 == 254) {
                throw new SsrfProtectionException("Access to instance metadata IP is forbidden (SSRF defense)");
            }
            // 100.100.100.200 (Alibaba Cloud Metadata)
            if (b0 == 100 && b1 == 100 && b2 == 100 && b3 == 200) {
                throw new SsrfProtectionException("Access to cloud metadata IP is forbidden (SSRF defense)");
            }
            // 127.0.0.0/8 (Loopback)
            if (b0 == 127) {
                throw new SsrfProtectionException("Access to loopback range is forbidden (SSRF defense)");
            }
            // 10.0.0.0/8 (Private RFC 1918)
            if (b0 == 10) {
                throw new SsrfProtectionException("Access to 10.0.0.0/8 private network is forbidden (SSRF defense)");
            }
            // 172.16.0.0/12 (172.16.0.0 - 172.31.255.255 Private RFC 1918)
            if (b0 == 172 && (b1 >= 16 && b1 <= 31)) {
                throw new SsrfProtectionException("Access to 172.16.0.0/12 private network is forbidden (SSRF defense)");
            }
            // 192.168.0.0/16 (Private RFC 1918)
            if (b0 == 192 && b1 == 168) {
                throw new SsrfProtectionException("Access to 192.168.0.0/16 private network is forbidden (SSRF defense)");
            }
            // 169.254.0.0/16 (Link-Local)
            if (b0 == 169 && b1 == 254) {
                throw new SsrfProtectionException("Access to 169.254.0.0/16 link-local network is forbidden (SSRF defense)");
            }
            // 100.64.0.0/10 (Carrier-Grade NAT RFC 6598: 100.64.0.0 to 100.127.255.255)
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) {
                throw new SsrfProtectionException("Access to 100.64.0.0/10 carrier-grade NAT network is forbidden (SSRF defense)");
            }
            // 198.18.0.0/15 (Benchmarking RFC 2544)
            if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                throw new SsrfProtectionException("Access to 198.18.0.0/15 benchmark network is forbidden (SSRF defense)");
            }
            // 0.0.0.0/8 (Current network)
            if (b0 == 0) {
                throw new SsrfProtectionException("Access to 0.0.0.0/8 current network is forbidden (SSRF defense)");
            }
            // 240.0.0.0/4 (Reserved / Future Use)
            if (b0 >= 240) {
                throw new SsrfProtectionException("Access to 240.0.0.0/4 reserved network is forbidden (SSRF defense)");
            }
        } else if (bytes.length == 16) {
            // 7. IPv6 Range Enforcement

            // 7.1 IPv4-mapped IPv6 address (::ffff:0:0/96)
            boolean isIpv4Mapped = true;
            for (int i = 0; i < 10; i++) {
                if (bytes[i] != 0) {
                    isIpv4Mapped = false;
                    break;
                }
            }
            if (isIpv4Mapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
                byte[] ipv4Bytes = new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]};
                try {
                    InetAddress mappedIpv4 = InetAddress.getByAddress(ipv4Bytes);
                    validateIpAddress(mappedIpv4, host + " [IPv4-mapped-IPv6]");
                    return;
                } catch (UnknownHostException ex) {
                    throw new SsrfProtectionException("Invalid IPv4-mapped IPv6 address: " + host, ex);
                }
            }

            // 7.2 IPv6 Unique Local Address (ULA - RFC 4193: fc00::/7)
            int firstByte = bytes[0] & 0xFF;
            if ((firstByte & 0xFE) == 0xFC) {
                throw new SsrfProtectionException("Access to IPv6 Unique Local Address (fc00::/7) is forbidden (SSRF defense): " + host);
            }

            // 7.3 IPv6 Link-Local (fe80::/10)
            if (firstByte == 0xFE && (bytes[1] & 0xC0) == 0x80) {
                throw new SsrfProtectionException("Access to IPv6 link-local address (fe80::/10) is forbidden (SSRF defense): " + host);
            }

            // 7.4 IPv6 Multicast (ff00::/8)
            if (firstByte == 0xFF) {
                throw new SsrfProtectionException("Access to IPv6 multicast address (ff00::/8) is forbidden (SSRF defense): " + host);
            }

            // 7.5 IPv6 Discard prefix (100::/64)
            if (bytes[0] == 0x01 && bytes[1] == 0x00) {
                throw new SsrfProtectionException("Access to IPv6 discard-only address prefix is forbidden (SSRF defense): " + host);
            }
        }
    }
}
