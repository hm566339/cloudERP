package com.erp.workflow.automation.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Enterprise Credential Cryptography Service.
 * Provides authenticated AES-256-GCM encryption for stored connector credentials,
 * webhook signing keys, and sensitive tokens.
 *
 * Uses a unique 12-byte cryptographically secure random IV per encryption and
 * 128-bit GCM authentication tags.
 */
@Service
@Slf4j
public class AutomationCryptoService {

    public static final String KNOWN_DEV_KEY = "Mark2CloudERPAutomationSecretMasterKey2026!";
    public static final int MIN_KEY_LENGTH = 32;

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_IV_LENGTH_BYTES = 12;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public AutomationCryptoService(
            @Value("${app.automation.master-key:${app.jwt.secret:}}") String masterKeySeed,
            @Value("${app.automation.allow-dev-keys:false}") boolean allowDevelopmentDefaults) {
        validateKeySeed(masterKeySeed, allowDevelopmentDefaults);
        this.secretKey = deriveKey(masterKeySeed.trim());
        log.info("AutomationCryptoService initialized with authenticated AES-256-GCM vault.");
    }

    public AutomationCryptoService(String masterKeySeed) {
        this(masterKeySeed, false);
    }

    private void validateKeySeed(String seed, boolean allowDevDefaults) {
        if (!StringUtils.hasText(seed)) {
            throw new IllegalStateException(
                    "CRITICAL SECURITY VIOLATION: 'app.automation.master-key' (APP_AUTOMATION_MASTER_KEY) is missing or blank. " +
                    "A secure external 256-bit encryption key must be provisioned for production vault security.");
        }

        if (seed.trim().length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException(
                    "CRITICAL SECURITY VIOLATION: 'app.automation.master-key' length is " + seed.trim().length() +
                    " characters, which is less than the required minimum of " + MIN_KEY_LENGTH + " characters.");
        }

        if (KNOWN_DEV_KEY.equals(seed.trim()) && !allowDevDefaults) {
            throw new IllegalStateException(
                    "CRITICAL SECURITY VIOLATION: Production startup rejected! 'app.automation.master-key' matches " +
                    "the known public development fallback key. A unique high-entropy production key must be provisioned.");
        }
    }

    private SecretKey deriveKey(String seed) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = digest.digest(seed.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to derive AES-256 encryption key", ex);
        }
    }

    /**
     * Encrypts plaintext string using AES-256-GCM.
     *
     * @param plaintext Sensitive data to encrypt
     * @return Base64-encoded string containing [12 bytes IV + ciphertext with 16 bytes tag]
     */
    public String encrypt(String plaintext) {
        if (!StringUtils.hasText(plaintext)) {
            return plaintext;
        }

        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec);

            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            ByteBuffer byteBuffer = ByteBuffer.allocate(iv.length + cipherText.length);
            byteBuffer.put(iv);
            byteBuffer.put(cipherText);

            return Base64.getEncoder().encodeToString(byteBuffer.array());
        } catch (Exception ex) {
            log.error("Failed to encrypt sensitive automation credential: {}", ex.getMessage());
            throw new SecurityException("Credential encryption failure", ex);
        }
    }

    /**
     * Decrypts AES-256-GCM Base64-encoded ciphertext and verifies authentication tag.
     *
     * @param encryptedBase64 Base64 string [IV + ciphertext + tag]
     * @return Decrypted plaintext string
     */
    public String decrypt(String encryptedBase64) {
        if (!StringUtils.hasText(encryptedBase64)) {
            return encryptedBase64;
        }

        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedBase64);
            if (decoded.length < GCM_IV_LENGTH_BYTES + 16) {
                throw new IllegalArgumentException("Encrypted payload too short to contain IV and GCM auth tag");
            }

            ByteBuffer byteBuffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            byteBuffer.get(iv);

            byte[] cipherText = new byte[byteBuffer.remaining()];
            byteBuffer.get(cipherText);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);

            byte[] plainBytes = cipher.doFinal(cipherText);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            log.error("Failed to decrypt or authenticate automation credential: {}", ex.getMessage());
            throw new SecurityException("Credential decryption failure or tag mismatch", ex);
        }
    }

    /**
     * Masks secret strings for safe UI display (e.g. ••••••••).
     */
    public String mask(String secret) {
        if (!StringUtils.hasText(secret)) {
            return "";
        }
        if (secret.length() <= 8) {
            return "••••••••";
        }
        return secret.substring(0, 3) + "••••••••" + secret.substring(secret.length() - 3);
    }
}
