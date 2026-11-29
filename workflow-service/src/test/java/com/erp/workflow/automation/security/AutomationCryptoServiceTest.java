package com.erp.workflow.automation.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutomationCryptoServiceTest {

    private AutomationCryptoService cryptoService;

    @BeforeEach
    void setUp() {
        cryptoService = new AutomationCryptoService("TestMasterEncryptionKeySeedForMark2CloudERP2026!");
    }

    @Test
    @DisplayName("Should successfully encrypt and decrypt plaintext using AES-256-GCM")
    void testEncryptDecryptRoundtrip() {
        String secret = "mock-erp-credential-secret-value-9999";
        String encrypted = cryptoService.encrypt(secret);

        assertNotNull(encrypted);
        assertNotEquals(secret, encrypted);

        String decrypted = cryptoService.decrypt(encrypted);
        assertEquals(secret, decrypted);
    }

    @Test
    @DisplayName("Should generate randomized IVs resulting in different ciphertexts for identical plaintext")
    void testUniqueIvPerEncryption() {
        String secret = "SuperSecretPassword123!";
        String cipher1 = cryptoService.encrypt(secret);
        String cipher2 = cryptoService.encrypt(secret);

        assertNotNull(cipher1);
        assertNotNull(cipher2);
        assertNotEquals(cipher1, cipher2, "Subsequent encryptions of the same plaintext must produce unique ciphertexts (random IV)");

        assertEquals(secret, cryptoService.decrypt(cipher1));
        assertEquals(secret, cryptoService.decrypt(cipher2));
    }

    @Test
    @DisplayName("Should fail authentication and reject tampered ciphertext")
    void testRejectTamperedCiphertext() {
        String secret = "ConfidentialPayloadData";
        String encrypted = cryptoService.encrypt(secret);

        // Tamper with the middle of the Base64 ciphertext
        char[] chars = encrypted.toCharArray();
        int flipIndex = chars.length / 2;
        chars[flipIndex] = chars[flipIndex] == 'A' ? 'B' : 'A';
        String tampered = new String(chars);

        assertThrows(SecurityException.class, () -> cryptoService.decrypt(tampered));
    }

    @Test
    @DisplayName("Should safely mask sensitive secrets for UI display")
    void testSecretMasking() {
        assertEquals("••••••••", cryptoService.mask("short"));
        assertEquals("erp••••••••123", cryptoService.mask("erp_secret_token_credential_123"));
        assertEquals("", cryptoService.mask(null));
        assertEquals("", cryptoService.mask(""));
    }
}
