package com.erp.workflow.automation.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SensitiveDataMaskerTest {

    private SensitiveDataMasker masker;

    @BeforeEach
    void setUp() {
        masker = new SensitiveDataMasker();
    }

    @Test
    @DisplayName("Should detect sensitive key names case-insensitively")
    void testIsSensitiveKey() {
        assertTrue(masker.isSensitiveKey("password"));
        assertTrue(masker.isSensitiveKey("PASSWORD"));
        assertTrue(masker.isSensitiveKey("secretToken"));
        assertTrue(masker.isSensitiveKey("secret_token"));
        assertTrue(masker.isSensitiveKey("api_key"));
        assertTrue(masker.isSensitiveKey("apiKey"));
        assertTrue(masker.isSensitiveKey("Authorization"));
        assertTrue(masker.isSensitiveKey("client_secret"));
        assertTrue(masker.isSensitiveKey("privateKey"));
        assertTrue(masker.isSensitiveKey("keyReference"));

        assertFalse(masker.isSensitiveKey("workflowName"));
        assertFalse(masker.isSensitiveKey("status"));
        assertFalse(masker.isSensitiveKey("companyId"));
        assertFalse(masker.isSensitiveKey("orderTotal"));
    }

    @Test
    @DisplayName("Should recursively mask sensitive keys in nested maps")
    void testMaskNestedMap() {
        Map<String, Object> input = new HashMap<>();
        input.put("username", "admin");
        input.put("password", "PlaintextPass123");
        input.put("apiKey", "live_secret_key_888");

        Map<String, Object> nested = new HashMap<>();
        nested.put("endpoint", "https://api.erp.internal");
        nested.put("token", "bearer-token-val");
        input.put("authConfig", nested);

        input.put("roles", List.of("ADMIN", "MANAGER"));

        Map<String, Object> masked = masker.maskMap(input);

        assertEquals("admin", masked.get("username"));
        assertEquals("********", masked.get("password"));
        assertEquals("********", masked.get("apiKey"));
        assertEquals(List.of("ADMIN", "MANAGER"), masked.get("roles"));

        @SuppressWarnings("unchecked")
        Map<String, Object> maskedNested = (Map<String, Object>) masked.get("authConfig");
        assertNotNull(maskedNested);
        assertEquals("https://api.erp.internal", maskedNested.get("endpoint"));
        assertEquals("********", maskedNested.get("token"));
    }

    @Test
    @DisplayName("Should mask Bearer tokens in authorization strings")
    void testMaskAuthHeaderStrings() {
        String rawHeader = "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.t-IDN";
        String masked = masker.maskStringValue(rawHeader);
        assertEquals("Bearer ********", masked);
    }
}
