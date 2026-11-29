package com.erp.workflow.automation.security;

import com.erp.workflow.automation.entity.AutomationWebhookEndpoint;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.repository.AutomationWebhookEndpointRepository;
import com.erp.workflow.automation.service.AutomationAuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationWebhookSecurityP0Test {

    private AutomationWebhookSecurityService webhookSecurity;
    private AutomationCryptoService cryptoService;
    private Map<UUID, AutomationWebhookEndpoint> endpointStore;

    private UUID companyId;
    private UUID endpointId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        endpointId = UUID.randomUUID();
        endpointStore = new HashMap<>();

        cryptoService = new AutomationCryptoService("ProductionMasterVaultKey2026_HighEntropySecureKey!#99", true);

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .name("Order Ingest")
                .companyId(companyId)
                .build();

        AutomationWebhookEndpoint endpoint = AutomationWebhookEndpoint.builder()
                .id(endpointId)
                .companyId(companyId)
                .workflow(workflow)
                .endpointPath("/webhook/orders")
                .secretToken("legacy_plaintext_secret_1234567890abcdef")
                .rateLimitPerMinute(60)
                .build();

        endpointStore.put(endpointId, endpoint);

        AutomationWebhookEndpointRepository webhookRepository = (AutomationWebhookEndpointRepository) Proxy.newProxyInstance(
                AutomationWebhookEndpointRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWebhookEndpointRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("findByIdAndCompanyId".equals(name)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationWebhookEndpoint ep = endpointStore.get(id);
                        if (ep != null && cId.equals(ep.getCompanyId())) {
                            return Optional.of(ep);
                        }
                        return Optional.empty();
                    } else if ("save".equals(name)) {
                        AutomationWebhookEndpoint ep = (AutomationWebhookEndpoint) args[0];
                        endpointStore.put(ep.getId(), ep);
                        return ep;
                    }
                    return null;
                }
        );

        AutomationAuditService auditService = (cId, wfId, exId, eventType, uId, uName, summary, details, ip) -> {};

        webhookSecurity = new AutomationWebhookSecurityService(webhookRepository, auditService, cryptoService);
    }

    @Test
    @DisplayName("SEC-02: Secret rotation encrypts secret at rest with enc:v1: prefix and returns plaintext ONCE")
    void testSecretRotationEncryptsAtRest() {
        String rawToken = webhookSecurity.rotateEndpointSecret(endpointId, companyId, UUID.randomUUID(), "admin");
        assertNotNull(rawToken);
        assertEquals(64, rawToken.length(), "Raw secret must be 256-bit hex token (64 hex characters)");

        AutomationWebhookEndpoint savedEndpoint = endpointStore.get(endpointId);
        String storedToken = savedEndpoint.getSecretToken();

        // Must start with explicit ciphertext format
        assertTrue(storedToken.startsWith(AutomationWebhookSecurityService.CIPHERTEXT_PREFIX));
        assertNotEquals(rawToken, storedToken);

        // Verification self-test
        String decrypted = webhookSecurity.resolveSecret(storedToken);
        assertEquals(rawToken, decrypted);
    }

    @Test
    @DisplayName("SEC-02: Legacy plaintext secret is recognized and successfully migrated to encrypted format")
    void testLegacyPlaintextSecretMigration() {
        AutomationWebhookEndpoint endpoint = endpointStore.get(endpointId);
        String legacyPlaintext = endpoint.getSecretToken();
        assertTrue(webhookSecurity.isLegacyPlaintext(legacyPlaintext));

        boolean migrated = webhookSecurity.migrateLegacyEndpointSecret(endpointId, companyId);
        assertTrue(migrated);

        String updatedToken = endpointStore.get(endpointId).getSecretToken();
        assertTrue(updatedToken.startsWith(AutomationWebhookSecurityService.CIPHERTEXT_PREFIX));
        assertFalse(webhookSecurity.isLegacyPlaintext(updatedToken));

        // Decrypted value matches the original legacy plaintext
        assertEquals(legacyPlaintext, webhookSecurity.resolveSecret(updatedToken));
    }

    @Test
    @DisplayName("SEC-02: Corrupted ciphertext or authentication tag mismatch throws SecurityException and rejects webhook")
    void testCorruptedCiphertextRejectsVerification() {
        // Create tampered ciphertext with enc:v1: prefix
        String tamperedToken = AutomationWebhookSecurityService.CIPHERTEXT_PREFIX + "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA==";

        SecurityException ex = assertThrows(SecurityException.class, () ->
                webhookSecurity.resolveSecret(tamperedToken));
        assertTrue(ex.getMessage().contains("tag mismatch or corrupted ciphertext"));

        // verifySignature gracefully fails closed (returns false)
        boolean valid = webhookSecurity.verifySignature("payload", tamperedToken, "sha256=12345");
        assertFalse(valid, "Corrupted secret token must fail closed and reject signature verification");
    }

    @Test
    @DisplayName("SEC-02: HMAC verification succeeds against encrypted stored secret")
    void testVerifySignatureWithEncryptedSecret() throws Exception {
        String rawToken = webhookSecurity.rotateEndpointSecret(endpointId, companyId, UUID.randomUUID(), "admin");
        String storedEncrypted = endpointStore.get(endpointId).getSecretToken();

        String payload = "{\"event\":\"order_created\",\"amount\":5000}";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(rawToken.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sigBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        String expectedSig = "sha256=" + HexFormat.of().formatHex(sigBytes);

        // Webhook security verifies signature against encrypted secret stored in DB
        boolean verified = webhookSecurity.verifySignature(payload, storedEncrypted, expectedSig);
        assertTrue(verified);
    }
}
