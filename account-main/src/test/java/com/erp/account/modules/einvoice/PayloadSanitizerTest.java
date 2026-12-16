package com.erp.account.modules.einvoice;

import com.erp.account.modules.einvoice.service.PayloadSanitizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PayloadSanitizerTest {

    @Test
    @DisplayName("Redacts all sensitive JSON fields across nested objects and arrays")
    void testSanitize_NestedJsonAndArrays() {
        String raw = "{"
                + "\"gstin\":\"27AAAAA0000A1Z5\","
                + "\"otp\":\"654321\","
                + "\"auth\":{\"password\":\"Secret1!\",\"irpApiPassword\":\"IrpPass#2\",\"irp_api_password\":\"IrpSnake#3\"},"
                + "\"credentials\":[{"
                + "  \"clientSecret\":\"cs-secret-val\","
                + "  \"portalPassword\":\"pp-secret-val\","
                + "  \"authToken\":\"jwt-token-val\""
                + "}],"
                + "\"headers\":{\"X-Auth-Token\":\"x-auth-secret\",\"Access-Token\":\"access-secret\",\"Authorization\":\"Bearer eyJabc.def\"}"
                + "}";

        String sanitized = PayloadSanitizer.sanitize(raw);

        assertFalse(sanitized.contains("654321"));
        assertFalse(sanitized.contains("Secret1!"));
        assertFalse(sanitized.contains("IrpPass#2"));
        assertFalse(sanitized.contains("IrpSnake#3"));
        assertFalse(sanitized.contains("cs-secret-val"));
        assertFalse(sanitized.contains("pp-secret-val"));
        assertFalse(sanitized.contains("jwt-token-val"));
        assertFalse(sanitized.contains("x-auth-secret"));
        assertFalse(sanitized.contains("access-secret"));
        assertFalse(sanitized.contains("eyJabc.def"));
        assertTrue(sanitized.contains("27AAAAA0000A1Z5"));
    }

    @Test
    @DisplayName("Redacts HTTP headers and URL query credentials in exception/log strings")
    void testSanitize_HeadersAndQueryParams() {
        String raw = "Failed call to https://api.example.com/auth?otp=112233&password=MyPass&token=Tok99\n"
                + "Authorization: Bearer super.jwt.token\n"
                + "X-Auth-Token: secret-x-auth\n"
                + "Access-Token: secret-access-tok";

        String sanitized = PayloadSanitizer.sanitize(raw);

        assertFalse(sanitized.contains("112233"));
        assertFalse(sanitized.contains("MyPass"));
        assertFalse(sanitized.contains("Tok99"));
        assertFalse(sanitized.contains("super.jwt.token"));
        assertFalse(sanitized.contains("secret-x-auth"));
        assertFalse(sanitized.contains("secret-access-tok"));
    }
}
