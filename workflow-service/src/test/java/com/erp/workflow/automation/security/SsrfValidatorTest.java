package com.erp.workflow.automation.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class SsrfValidatorTest {

    private SsrfValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SsrfValidator();
    }

    @Test
    @DisplayName("Should permit valid public HTTP/HTTPS URLs")
    void testPermitValidPublicUrls() {
        URI uri = validator.validateUrl("https://93.184.216.34/get");
        assertNotNull(uri);
        assertEquals("93.184.216.34", uri.getHost());
        assertEquals("https", uri.getScheme());
    }

    @Test
    @DisplayName("Should block unsupported non-HTTP protocols (SSRF Defense)")
    void testBlockNonHttpProtocols() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("file:///etc/passwd"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("gopher://127.0.0.1:6379/_INFO"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("ftp://ftp.example.com/file.txt"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("ldap://localhost:389/o=Company"));
    }

    @Test
    @DisplayName("Should block loopback and localhost URLs (SSRF Defense)")
    void testBlockLoopbackAndLocalhost() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://localhost:8080/actuator"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://127.0.0.1:8080/api"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://127.0.0.2:9000"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://[::1]:8080/admin"));
    }

    @Test
    @DisplayName("Should block cloud provider instance metadata URLs (SSRF Defense)")
    void testBlockCloudMetadataEndpoints() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://169.254.169.254/latest/meta-data/"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://metadata.google.internal/computeMetadata/v1/"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://100.100.100.200/latest/meta-data/"));
    }

    @Test
    @DisplayName("Should block private RFC 1918 internal subnets (SSRF Defense)")
    void testBlockPrivateSubnets() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://10.0.0.1:8080/internal"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://192.168.1.100/admin"));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("http://172.16.5.10/database"));
    }

    @Test
    @DisplayName("Should reject empty or malformed URLs")
    void testRejectEmptyOrMalformed() {
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl(""));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("   "));
        assertThrows(SsrfProtectionException.class, () -> validator.validateUrl("not_a_valid_url"));
    }
}
