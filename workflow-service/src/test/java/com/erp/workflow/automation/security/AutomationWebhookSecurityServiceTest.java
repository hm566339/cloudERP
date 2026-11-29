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
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationWebhookSecurityServiceTest {

    private AutomationWebhookSecurityService webhookSecurity;
    private AutomationWebhookEndpointRepository webhookRepository;
    private AutomationAuditService auditService;
    private Map<UUID, AutomationWebhookEndpoint> endpointStore;

    private UUID companyId;
    private UUID endpointId;
    private String currentSecret;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        endpointId = UUID.randomUUID();
        currentSecret = "c18f9467643285e68379471584b4c73082a933f7894a4b1234567890abcdef12";
        endpointStore = new HashMap<>();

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
                .secretToken(currentSecret)
                .rateLimitPerMinute(5)
                .build();

        endpointStore.put(endpointId, endpoint);

        webhookRepository = (AutomationWebhookEndpointRepository) Proxy.newProxyInstance(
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

        auditService = (cId, wfId, exId, eventType, uId, uName, summary, details, ip) -> {};

        webhookSecurity = new AutomationWebhookSecurityService(webhookRepository, auditService);
    }

    @Test
    @DisplayName("Should generate a cryptographically high-entropy 256-bit token (64 hex chars)")
    void testGenerateSecureToken() {
        String token1 = webhookSecurity.generateSecureToken();
        String token2 = webhookSecurity.generateSecureToken();

        assertNotNull(token1);
        assertEquals(64, token1.length(), "256-bit token must be 64 hexadecimal characters");
        assertNotEquals(token1, token2);
    }

    @Test
    @DisplayName("Should verify valid HMAC-SHA256 signature in constant time")
    void testVerifyValidSignature() throws Exception {
        String body = "{\"event\":\"order.created\",\"amount\":2500}";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(currentSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] rawSig = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
        String expectedHex = HexFormat.of().formatHex(rawSig);

        assertTrue(webhookSecurity.verifySignature(body, currentSecret, expectedHex));
        assertTrue(webhookSecurity.verifySignature(body, currentSecret, "sha256=" + expectedHex));

        // Tampered payload must fail
        assertFalse(webhookSecurity.verifySignature(body + "tampered", currentSecret, expectedHex));
        // Wrong secret must fail
        assertFalse(webhookSecurity.verifySignature(body, "wrong_secret_key", expectedHex));
    }

    @Test
    @DisplayName("Should enforce replay protection window (300 seconds)")
    void testTimestampReplayDefense() {
        long now = Instant.now().getEpochSecond();
        assertTrue(webhookSecurity.verifyTimestamp(String.valueOf(now)));
        assertTrue(webhookSecurity.verifyTimestamp(String.valueOf(now - 120))); // 2 minutes ago is valid

        // 6 minutes ago must be rejected
        assertFalse(webhookSecurity.verifyTimestamp(String.valueOf(now - 360)));
        // 6 minutes in the future must be rejected
        assertFalse(webhookSecurity.verifyTimestamp(String.valueOf(now + 360)));
    }

    @Test
    @DisplayName("Should enforce per-endpoint rate limits")
    void testRateLimiting() {
        UUID epId = UUID.randomUUID();
        // Limit is 3 per minute
        assertTrue(webhookSecurity.checkRateLimit(epId, 3));
        assertTrue(webhookSecurity.checkRateLimit(epId, 3));
        assertTrue(webhookSecurity.checkRateLimit(epId, 3));

        // 4th call must be blocked
        assertFalse(webhookSecurity.checkRateLimit(epId, 3));
    }

    @Test
    @DisplayName("Should rotate endpoint secret and update storage")
    void testRotateSecret() {
        String newSecret = webhookSecurity.rotateEndpointSecret(endpointId, companyId, UUID.randomUUID(), "sec_admin");
        assertNotNull(newSecret);
        assertNotEquals(currentSecret, newSecret);
        assertTrue(endpointStore.get(endpointId).getSecretToken().startsWith(AutomationWebhookSecurityService.CIPHERTEXT_PREFIX));
        assertEquals(newSecret, webhookSecurity.resolveSecret(endpointStore.get(endpointId).getSecretToken()));
    }
}
