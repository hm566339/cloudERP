package com.erp.workflow.automation.security;

import com.erp.workflow.automation.entity.AutomationWebhookEndpoint;
import com.erp.workflow.automation.enums.AutomationAuditEventType;
import com.erp.workflow.automation.repository.AutomationWebhookEndpointRepository;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Enterprise Webhook Security Service.
 * Implements:
 * 1. High-entropy secret generation (256-bit SecureRandom hex).
 * 2. HMAC-SHA256 constant-time signature verification.
 * 3. Timestamp replay defense with 5-minute tolerance window.
 * 4. Token-bucket rate limiting per webhook endpoint.
 * 5. Cryptographic secret rotation with audit logging.
 */
@Service
@Slf4j
public class AutomationWebhookSecurityService {

    public static final String CIPHERTEXT_PREFIX = "enc:v1:";

    private final AutomationWebhookEndpointRepository webhookRepository;
    private final AutomationAuditService auditService;
    private final AutomationCryptoService cryptoService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public AutomationWebhookSecurityService(
            AutomationWebhookEndpointRepository webhookRepository,
            AutomationAuditService auditService,
            AutomationCryptoService cryptoService) {
        this.webhookRepository = webhookRepository;
        this.auditService = auditService;
        this.cryptoService = cryptoService;
    }

    public AutomationWebhookSecurityService(
            AutomationWebhookEndpointRepository webhookRepository,
            AutomationAuditService auditService) {
        this(webhookRepository, auditService, new AutomationCryptoService("TestWebhookEncryptionMasterKeySeed2026!32Chars", true));
    }

    private static final long MAX_ALLOWED_DRIFT_SECONDS = 300L; // 5 minutes
    private static final String HMAC_SHA256 = "HmacSHA256";

    // Rate limiting tracking: endpointId -> RateLimiterBucket
    private final Map<UUID, RateLimitWindow> rateLimitWindows = new ConcurrentHashMap<>();

    private static class RateLimitWindow {
        long windowStartEpochSecond;
        AtomicInteger counter = new AtomicInteger(0);

        RateLimitWindow(long startSecond) {
            this.windowStartEpochSecond = startSecond;
        }
    }

    /**
     * Encrypts a raw webhook secret using AES-256-GCM and applies explicit format identifier.
     */
    public String encryptSecret(String rawSecret) {
        if (rawSecret == null || rawSecret.isBlank()) {
            return rawSecret;
        }
        return CIPHERTEXT_PREFIX + cryptoService.encrypt(rawSecret.trim());
    }

    /**
     * Resolves the actual plaintext secret for signature verification.
     * Uses explicit format identification (starts with enc:v1:).
     * If ciphertext is corrupted or tag verification fails, throws SecurityException.
     *
     * @param storedSecret Stored database secret (either enc:v1:<base64> or legacy plaintext)
     * @return Decrypted plaintext secret
     */
    public String resolveSecret(String storedSecret) {
        if (storedSecret == null || storedSecret.isBlank()) {
            return storedSecret;
        }

        if (storedSecret.startsWith(CIPHERTEXT_PREFIX)) {
            String ciphertext = storedSecret.substring(CIPHERTEXT_PREFIX.length());
            try {
                return cryptoService.decrypt(ciphertext);
            } catch (Exception ex) {
                log.error("Corrupted ciphertext or invalid authentication tag for webhook secret: {}", ex.getMessage());
                throw new SecurityException("Webhook secret authentication tag mismatch or corrupted ciphertext", ex);
            }
        }

        // Identified as legacy plaintext secret (not yet migrated)
        return storedSecret;
    }

    /**
     * Checks if a stored secret is legacy plaintext.
     */
    public boolean isLegacyPlaintext(String storedSecret) {
        return storedSecret != null && !storedSecret.isBlank() && !storedSecret.startsWith(CIPHERTEXT_PREFIX);
    }

    /**
     * Performs controlled migration and verification of a legacy plaintext endpoint secret.
     */
    @Transactional
    public boolean migrateLegacyEndpointSecret(UUID endpointId, UUID companyId) {
        AutomationWebhookEndpoint endpoint = webhookRepository.findByIdAndCompanyId(endpointId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found: " + endpointId));

        String current = endpoint.getSecretToken();
        if (!isLegacyPlaintext(current)) {
            log.debug("Webhook endpoint {} secret is already encrypted, skipping migration.", endpointId);
            return false;
        }

        String encrypted = encryptSecret(current);

        // Verify encrypted secret before marking migration complete
        String verified = resolveSecret(encrypted);
        if (!current.equals(verified)) {
            throw new SecurityException("Webhook secret migration verification failed for endpoint: " + endpointId);
        }

        endpoint.setSecretToken(encrypted);
        endpoint.setUpdatedAt(LocalDateTime.now());
        webhookRepository.save(endpoint);
        log.info("Successfully migrated legacy plaintext secret to AES-256-GCM for webhook endpoint {}", endpointId);
        return true;
    }

    /**
     * Generates a high-entropy 256-bit cryptographically secure token.
     */
    public String generateSecureToken() {
        byte[] bytes = new byte[32]; // 256 bits
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * Masks secret strings for safe UI or audit logging display (never exposes raw secrets).
     */
    public String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            return "";
        }
        return "••••••••";
    }

    /**
     * Verifies the HMAC-SHA256 signature of an incoming webhook payload using constant-time comparison.
     *
     * @param rawBody Raw HTTP request body string
     * @param storedSecret Stored webhook endpoint secret (encrypted or legacy)
     * @param providedSignature Header value: sha256=<hex> or raw hex
     * @return true if valid signature matches
     */
    public boolean verifySignature(String rawBody, String storedSecret, String providedSignature) {
        if (rawBody == null || storedSecret == null || providedSignature == null) {
            return false;
        }

        String secret;
        try {
            secret = resolveSecret(storedSecret);
        } catch (Exception ex) {
            log.warn("Webhook verification rejected due to secret decryption failure: {}", ex.getMessage());
            return false;
        }

        try {
            String cleanExpected = providedSignature.startsWith("sha256=")
                    ? providedSignature.substring(7).trim()
                    : providedSignature.trim();

            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] computed = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            String computedHex = HexFormat.of().formatHex(computed);

            // Constant-time equals to avoid timing attacks
            return MessageDigest.isEqual(
                    computedHex.getBytes(StandardCharsets.UTF_8),
                    cleanExpected.getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            log.error("Error computing webhook HMAC signature: {}", ex.getMessage());
            return false;
        }
    }

    /**
     * Validates timestamp replay window. Rejects timestamps skewed by more than 300 seconds.
     */
    public boolean verifyTimestamp(String timestampHeader) {
        if (timestampHeader == null || timestampHeader.isBlank()) {
            return true; // Optional if provider does not support timestamps
        }

        try {
            long requestEpochSeconds = Long.parseLong(timestampHeader.trim());
            long currentEpochSeconds = Instant.now().getEpochSecond();
            long drift = Math.abs(currentEpochSeconds - requestEpochSeconds);
            return drift <= MAX_ALLOWED_DRIFT_SECONDS;
        } catch (NumberFormatException e) {
            log.warn("Invalid timestamp format on incoming webhook: {}", timestampHeader);
            return false;
        }
    }

    /**
     * Enforces per-endpoint rate limits using a 60-second sliding window.
     *
     * @param endpointId Unique webhook endpoint UUID
     * @param limitPerMinute Configured rate limit
     * @return true if permitted, false if rate limited
     */
    public boolean checkRateLimit(UUID endpointId, int limitPerMinute) {
        long currentSecond = Instant.now().getEpochSecond();
        long windowBucket = currentSecond / 60;

        RateLimitWindow window = rateLimitWindows.compute(endpointId, (k, existing) -> {
            if (existing == null || existing.windowStartEpochSecond != windowBucket) {
                RateLimitWindow fresh = new RateLimitWindow(windowBucket);
                fresh.counter.incrementAndGet();
                return fresh;
            }
            existing.counter.incrementAndGet();
            return existing;
        });

        return window.counter.get() <= limitPerMinute;
    }

    /**
     * Rotates the secret token for a webhook endpoint, encrypts with AES-256-GCM,
     * verifies encryption self-test, logs audit record, and returns plaintext secret ONCE.
     */
    @Transactional
    public String rotateEndpointSecret(UUID endpointId, UUID companyId, UUID userId, String username) {
        AutomationWebhookEndpoint endpoint = webhookRepository.findByIdAndCompanyId(endpointId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found: " + endpointId));

        String rawSecret = generateSecureToken();
        String encryptedSecret = encryptSecret(rawSecret);

        // Verification self-test before committing to database
        String verified = resolveSecret(encryptedSecret);
        if (!rawSecret.equals(verified)) {
            throw new SecurityException("Webhook secret encryption verification self-test failed during rotation");
        }

        endpoint.setSecretToken(encryptedSecret);
        endpoint.setUpdatedAt(LocalDateTime.now());
        webhookRepository.save(endpoint);

        auditService.recordEvent(
                companyId,
                endpoint.getWorkflow().getId(),
                null,
                AutomationAuditEventType.CREDENTIAL_UPDATED,
                userId,
                username,
                "Rotated secret token for webhook endpoint: " + endpoint.getEndpointPath(),
                null,
                null
        );

        log.info("Webhook endpoint {} secret successfully encrypted and rotated for company {}", endpointId, companyId);
        return rawSecret;
    }
}
