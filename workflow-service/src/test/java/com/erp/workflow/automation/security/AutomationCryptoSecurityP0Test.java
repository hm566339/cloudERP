package com.erp.workflow.automation.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutomationCryptoSecurityP0Test {

    @Test
    @DisplayName("SEC-01: Startup must fail when master key is missing or blank")
    void testStartupFailsWhenKeyMissing() {
        IllegalStateException ex1 = assertThrows(IllegalStateException.class, () ->
                new AutomationCryptoService("", false));
        assertTrue(ex1.getMessage().contains("missing or blank"));

        IllegalStateException ex2 = assertThrows(IllegalStateException.class, () ->
                new AutomationCryptoService("   ", false));
        assertTrue(ex2.getMessage().contains("missing or blank"));
    }

    @Test
    @DisplayName("SEC-01: Startup must fail when master key is weak (< 32 characters)")
    void testStartupFailsWhenKeyTooShort() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new AutomationCryptoService("ShortKey123!", false));
        assertTrue(ex.getMessage().contains("less than the required minimum of 32 characters"));
    }

    @Test
    @DisplayName("SEC-01: Startup must fail when master key matches known development default in production mode")
    void testStartupFailsWhenUsingDefaultDevKeyInProduction() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                new AutomationCryptoService(AutomationCryptoService.KNOWN_DEV_KEY, false));
        assertTrue(ex.getMessage().contains("matches the known public development fallback key"));
    }

    @Test
    @DisplayName("SEC-01: Startup succeeds with strong 256-bit key")
    void testStartupSucceedsWithStrongKey() {
        String strongKey = "ProductionMasterVaultKey2026_HighEntropySecureKey!#99";
        AutomationCryptoService service = new AutomationCryptoService(strongKey, false);
        assertNotNull(service);

        String secret = "confidential-api-token-9999";
        String cipher = service.encrypt(secret);
        assertNotNull(cipher);
        assertEquals(secret, service.decrypt(cipher));
    }

    @Test
    @DisplayName("SEC-01: Test environment can explicitly allow development key")
    void testDevEnvironmentCanAllowDevKey() {
        AutomationCryptoService service = new AutomationCryptoService(AutomationCryptoService.KNOWN_DEV_KEY, true);
        assertNotNull(service);
        assertEquals("test", service.decrypt(service.encrypt("test")));
    }
}
