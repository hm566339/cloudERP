package com.erp.account.modules.einvoice;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.common.exception.UnauthorizedException;
import com.erp.account.modules.einvoice.config.IrisEInvoiceProperties;
import com.erp.account.modules.einvoice.dto.*;
import com.erp.account.modules.einvoice.entity.PlatformIrpConfigAuditLog;
import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import com.erp.account.modules.einvoice.repository.PlatformIrpConfigAuditLogRepository;
import com.erp.account.modules.einvoice.repository.PlatformIrpProviderConfigRepository;
import com.erp.account.modules.einvoice.service.EInvoiceCryptoService;
import com.erp.account.modules.einvoice.service.impl.PlatformIrpConfigServiceImpl;
import com.erp.account.security.CurrentUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformIrpConfigServiceTest {

    @Mock
    private PlatformIrpProviderConfigRepository configRepository;
    @Mock
    private PlatformIrpConfigAuditLogRepository auditLogRepository;

    private EInvoiceCryptoService cryptoService;
    private IrisEInvoiceProperties irisProperties;
    private PlatformIrpConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        cryptoService = new EInvoiceCryptoService("01234567890123456789012345678901");
        irisProperties = new IrisEInvoiceProperties();
        service = new PlatformIrpConfigServiceImpl(configRepository, auditLogRepository, cryptoService, irisProperties);
        lenient().when(auditLogRepository.save(any(PlatformIrpConfigAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
    }

    private void authenticateAs(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("actor", "N/A",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        CurrentUserContext.setUserId(UUID.randomUUID());
        CurrentUserContext.setUsername("actor@mark2.in");
        CurrentUserContext.setUserRole(role);
    }

    @Test
    @DisplayName("Only SYSTEM_ADMIN can read/write/rotate/approve platform IRIS config; Org Admin gets 403 and unauth gets 401")
    void testAuthorization_SystemAdminOnly() {
        // Unauthenticated -> 401
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
        assertThrows(UnauthorizedException.class, () -> service.getConfig("SANDBOX"));
        assertThrows(UnauthorizedException.class, () -> service.saveOrUpdateConfig("SANDBOX", new PlatformIrpConfigRequestDto()));

        // Ordinary Organization Owner / Admin -> 403
        authenticateAs("ORGANIZATION_OWNER");
        assertThrows(ForbiddenException.class, () -> service.getConfig("SANDBOX"));
        assertThrows(ForbiddenException.class, () -> service.saveOrUpdateConfig("SANDBOX", new PlatformIrpConfigRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.rotateCredentials("SANDBOX", new PlatformIrpRotateRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.updateApprovalStatus("SANDBOX", new PlatformIrpApprovalRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.getAuditLogs("SANDBOX"));

        authenticateAs("ADMIN");
        assertThrows(ForbiddenException.class, () -> service.getConfig("SANDBOX"));
    }

    @Test
    @DisplayName("System Admin saves encrypted credentials, GET returns masked values only, and approval requires verified record")
    void testSaveMaskAndVerifiedApprovalFlow() {
        authenticateAs("SYSTEM_ADMIN");

        Map<String, PlatformIrpProviderConfig> store = new HashMap<>();
        when(configRepository.findByProviderAndEnvironment(eq(EInvoiceProviderType.IRIS_IRP), anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(1))));
        when(configRepository.findByProviderAndEnvironmentAndIsActiveTrue(eq(EInvoiceProviderType.IRIS_IRP), anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(1)))
                        .filter(c -> Boolean.TRUE.equals(c.getIsActive())));
        when(configRepository.save(any(PlatformIrpProviderConfig.class))).thenAnswer(inv -> {
            PlatformIrpProviderConfig c = inv.getArgument(0);
            if (c.getId() == null) c.setId(UUID.randomUUID());
            store.put(c.getEnvironment(), c);
            return c;
        });

        PlatformIrpConfigRequestDto req = PlatformIrpConfigRequestDto.builder()
                .portalId("PORTAL-ID-9999")
                .portalUsername("iris_partner_user")
                .portalPassword("SuperSecretPortal#1")
                .coreClientId("CORE-CLIENT-8888")
                .coreClientSecret("SuperSecretCore#2")
                .isActive(true)
                .build();

        PlatformIrpConfigResponseDto saved = service.saveOrUpdateConfig("SANDBOX", req);
        assertTrue(saved.isConfigured());
        assertEquals(PlatformApprovalStatus.PENDING_APPROVAL, saved.getApprovalStatus());
        assertTrue(saved.isHasPortalPassword());
        assertTrue(saved.isHasCoreClientSecret());
        assertEquals("********9999", saved.getMaskedPortalId());
        assertEquals("********8888", saved.getMaskedCoreClientId());
        assertFalse(saved.toString().contains("SuperSecretPortal#1"));
        assertFalse(saved.toString().contains("SuperSecretCore#2"));

        // Stored DB entity has encrypted fields, never plaintext
        PlatformIrpProviderConfig persisted = store.get("SANDBOX");
        assertTrue(persisted.getEncryptedPortalId().startsWith("ENC:v1:"));
        assertTrue(persisted.getEncryptedPortalPassword().startsWith("ENC:v1:"));
        assertTrue(persisted.getEncryptedCoreClientSecret().startsWith("ENC:v1:"));

        // PRODUCTION remains completely unconfigured (strict isolation)
        PlatformIrpConfigResponseDto prod = service.getConfig("PRODUCTION");
        assertFalse(prod.isConfigured());
        assertEquals(PlatformApprovalStatus.NOT_CONFIGURED, prod.getApprovalStatus());

        // Cannot resolve runtime config before verified approval
        BadRequestException unapprovedEx = assertThrows(BadRequestException.class,
                () -> service.resolveActiveRuntimeConfig("SANDBOX"));
        assertEquals("IRIS_PLATFORM_NOT_APPROVED", unapprovedEx.getErrorCode());

        // Cannot mark VERIFIED_APPROVED without approvalReference + confirmation
        BadRequestException noRefEx = assertThrows(BadRequestException.class,
                () -> service.updateApprovalStatus("SANDBOX", PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .verifiedApprovalRecordConfirmed(false)
                        .build()));
        assertEquals("VERIFIED_APPROVAL_RECORD_REQUIRED", noRefEx.getErrorCode());

        // Verified approval succeeds and runtime config resolves exclusively from DB
        PlatformIrpConfigResponseDto approved = service.updateApprovalStatus("SANDBOX",
                PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .approvalReference("IRIS-APPROVAL-TICKET-2026-01")
                        .verifiedApprovalRecordConfirmed(true)
                        .build());
        assertEquals(PlatformApprovalStatus.VERIFIED_APPROVED, approved.getApprovalStatus());

        PlatformIrpResolvedConfig runtime = service.resolveActiveRuntimeConfig("SANDBOX");
        assertEquals("PORTAL-ID-9999", runtime.getPortalId());
        assertEquals("SuperSecretPortal#1", runtime.getPortalPassword());
        assertEquals("SuperSecretCore#2", runtime.getCoreClientSecret());

        // PRODUCTION still fails closed
        BadRequestException prodFail = assertThrows(BadRequestException.class,
                () -> service.resolveActiveRuntimeConfig("PRODUCTION"));
        assertEquals("IRIS_PLATFORM_NOT_CONFIGURED", prodFail.getErrorCode());
    }

    @Test
    @DisplayName("Credential rotation re-encrypts secrets under active key version and audits without exposing secrets")
    void testRotateCredentials_ReEncryptsUnderNewKeyVersion() {
        authenticateAs("SYSTEM_ADMIN");
        EInvoiceCryptoService rotatedCrypto = new EInvoiceCryptoService(
                "01234567890123456789012345678901",
                "v2",
                Map.of("v2", "98765432109876543210987654321098")
        );
        PlatformIrpConfigServiceImpl rotatedService = new PlatformIrpConfigServiceImpl(
                configRepository, auditLogRepository, rotatedCrypto, irisProperties);

        PlatformIrpProviderConfig existing = PlatformIrpProviderConfig.builder()
                .id(UUID.randomUUID())
                .provider(EInvoiceProviderType.IRIS_IRP)
                .environment("SANDBOX")
                .portalBaseUrl("https://api.sandbox.portal.irisirp.com")
                .coreBaseUrl("https://api.sandbox.core.irisirp.com")
                .encryptedPortalId(cryptoService.encrypt("PORTAL-1"))
                .encryptedPortalUsername(cryptoService.encrypt("USER-1"))
                .encryptedPortalPassword(cryptoService.encrypt("PASS-1"))
                .encryptedCoreClientId(cryptoService.encrypt("CLIENT-1"))
                .encryptedCoreClientSecret(cryptoService.encrypt("SECRET-1"))
                .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                .isActive(true)
                .build();

        when(configRepository.findByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(existing));
        when(configRepository.save(any(PlatformIrpProviderConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        rotatedService.rotateCredentials("SANDBOX", PlatformIrpRotateRequestDto.builder().remarks("Key rotation").build());

        assertTrue(existing.getEncryptedPortalPassword().startsWith("ENC:v2:"));
        assertTrue(existing.getEncryptedCoreClientSecret().startsWith("ENC:v2:"));
        assertEquals("PASS-1", rotatedCrypto.decrypt(existing.getEncryptedPortalPassword()));
        assertEquals("SECRET-1", rotatedCrypto.decrypt(existing.getEncryptedCoreClientSecret()));
        verify(auditLogRepository).save(argThat(a ->
                "CREDENTIALS_ROTATED".equals(a.getAction())
                        && !a.getSanitizedDetails().contains("PASS-1")
                        && !a.getSanitizedDetails().contains("SECRET-1")));
    }
}
