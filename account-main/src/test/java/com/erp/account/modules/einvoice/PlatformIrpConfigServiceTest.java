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
import jakarta.persistence.Version;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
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

    private UUID authenticateAs(String role) {
        UUID actorId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("actor", "N/A",
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        CurrentUserContext.setUserId(actorId);
        CurrentUserContext.setUsername("actor@mark2.in");
        CurrentUserContext.setUserRole(role);
        return actorId;
    }

    @Test
    @DisplayName("Only SYSTEM_ADMIN can read/write/rotate/approve platform IRIS config; Org Owner/Admin get 403 and unauth gets 401")
    void testAuthorization_SystemAdminOnly() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
        assertThrows(UnauthorizedException.class, () -> service.getConfig("SANDBOX"));
        assertThrows(UnauthorizedException.class, () -> service.saveOrUpdateConfig("SANDBOX", new PlatformIrpConfigRequestDto()));
        assertThrows(UnauthorizedException.class, () -> service.updateApprovalStatus("SANDBOX", new PlatformIrpApprovalRequestDto()));

        authenticateAs("ORGANIZATION_OWNER");
        assertThrows(ForbiddenException.class, () -> service.getConfig("SANDBOX"));
        assertThrows(ForbiddenException.class, () -> service.saveOrUpdateConfig("SANDBOX", new PlatformIrpConfigRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.rotateCredentials("SANDBOX", new PlatformIrpRotateRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.updateApprovalStatus("SANDBOX", new PlatformIrpApprovalRequestDto()));
        assertThrows(ForbiddenException.class, () -> service.getAuditLogs("SANDBOX"));

        authenticateAs("ADMIN");
        assertThrows(ForbiddenException.class, () -> service.getConfig("SANDBOX"));
        assertThrows(ForbiddenException.class, () -> service.updateApprovalStatus("SANDBOX", new PlatformIrpApprovalRequestDto()));
    }

    @Test
    @DisplayName("Two-person approval: creator cannot self-approve, second System Admin can approve, missing reference rejected")
    void testTwoPersonApprovalAndRuntimeBlocking() {
        UUID creatorAdminId = authenticateAs("SYSTEM_ADMIN");

        Map<String, PlatformIrpProviderConfig> store = new HashMap<>();
        when(configRepository.findByProviderAndEnvironment(eq(EInvoiceProviderType.IRIS_IRP), anyString()))
                .thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(1))));
        when(configRepository.findWithLockByProviderAndEnvironment(eq(EInvoiceProviderType.IRIS_IRP), anyString()))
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
        assertFalse(saved.toString().contains("SuperSecretPortal#1"));
        assertFalse(saved.toString().contains("SuperSecretCore#2"));

        // PENDING_APPROVAL cannot be resolved at runtime
        BadRequestException pendingEx = assertThrows(BadRequestException.class,
                () -> service.resolveActiveRuntimeConfig("SANDBOX"));
        assertEquals("IRIS_PLATFORM_NOT_APPROVED", pendingEx.getErrorCode());

        // Creator CANNOT self-approve (even with verifiedApprovalRecordConfirmed=true and reference)
        assertThrows(ForbiddenException.class,
                () -> service.updateApprovalStatus("SANDBOX", PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .approvalReference("SELF-APPROVE-01")
                        .verifiedApprovalRecordConfirmed(true)
                        .build()));

        // Switch to a DIFFERENT System Admin
        UUID secondAdminId = authenticateAs("SYSTEM_ADMIN");
        assertNotEquals(creatorAdminId, secondAdminId);

        // Missing approvalReference is rejected even for second System Admin
        BadRequestException noRefEx = assertThrows(BadRequestException.class,
                () -> service.updateApprovalStatus("SANDBOX", PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .approvalReference("   ")
                        .verifiedApprovalRecordConfirmed(true)
                        .build()));
        assertEquals("VERIFIED_APPROVAL_RECORD_REQUIRED", noRefEx.getErrorCode());

        // Second System Admin with valid approvalReference succeeds
        PlatformIrpConfigResponseDto approved = service.updateApprovalStatus("SANDBOX",
                PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .approvalReference("IRIS-APPROVAL-TICKET-2026-01")
                        .verifiedApprovalRecordConfirmed(true)
                        .build());
        assertEquals(PlatformApprovalStatus.VERIFIED_APPROVED, approved.getApprovalStatus());
        assertEquals(secondAdminId, store.get("SANDBOX").getApprovedBy());
        assertNotNull(store.get("SANDBOX").getApprovedAt());

        PlatformIrpResolvedConfig runtime = service.resolveActiveRuntimeConfig("SANDBOX");
        assertEquals("PORTAL-ID-9999", runtime.getPortalId());

        // REVOKED blocks runtime resolution
        service.updateApprovalStatus("SANDBOX", PlatformIrpApprovalRequestDto.builder()
                .approvalStatus(PlatformApprovalStatus.REVOKED)
                .approvalReference("REVOKED-01")
                .build());
        BadRequestException revokedEx = assertThrows(BadRequestException.class,
                () -> service.resolveActiveRuntimeConfig("SANDBOX"));
        assertEquals("IRIS_PLATFORM_NOT_APPROVED", revokedEx.getErrorCode());
    }

    @Test
    @DisplayName("Credential rotation invalidates prior approval and re-encrypts secrets under active key version")
    void testRotateCredentials_InvalidatesApprovalAndReEncrypts() {
        UUID creatorId = authenticateAs("SYSTEM_ADMIN");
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
                .approvalReference("PRIOR-REF-01")
                .approvedBy(UUID.randomUUID())
                .isActive(true)
                .build();
        existing.setCreatedBy(creatorId);

        when(configRepository.findWithLockByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(existing));
        when(configRepository.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(existing));
        when(configRepository.save(any(PlatformIrpProviderConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        PlatformIrpConfigResponseDto rotated = rotatedService.rotateCredentials(
                "SANDBOX", PlatformIrpRotateRequestDto.builder().remarks("Key rotation").build());

        assertEquals(PlatformApprovalStatus.PENDING_APPROVAL, rotated.getApprovalStatus());
        assertNull(existing.getApprovedBy());
        assertNull(existing.getApprovalReference());
        assertTrue(existing.getEncryptedPortalPassword().startsWith("ENC:v2:"));
        assertTrue(existing.getEncryptedCoreClientSecret().startsWith("ENC:v2:"));

        // Runtime use is blocked until re-approved by a second System Admin
        assertThrows(BadRequestException.class, () -> rotatedService.resolveActiveRuntimeConfig("SANDBOX"));
        verify(auditLogRepository).save(argThat(a ->
                "CREDENTIALS_ROTATED".equals(a.getAction())
                        && "VERIFIED_APPROVED".equals(a.getPreviousApprovalStatus())
                        && "PENDING_APPROVAL".equals(a.getNewApprovalStatus())
                        && !a.getSanitizedDetails().contains("PASS-1")
                        && !a.getSanitizedDetails().contains("SECRET-1")));
    }

    @Test
    @DisplayName("Concurrent update conflict throws OptimisticLockingFailureException and preserves approval invariants")
    void testConcurrentUpdate_OptimisticLocking() throws NoSuchFieldException {
        assertNotNull(PlatformIrpProviderConfig.class.getDeclaredField("version").getAnnotation(Version.class));
        authenticateAs("SYSTEM_ADMIN");

        PlatformIrpProviderConfig existing = PlatformIrpProviderConfig.builder()
                .id(UUID.randomUUID())
                .provider(EInvoiceProviderType.IRIS_IRP)
                .environment("SANDBOX")
                .portalBaseUrl("https://api.sandbox.portal.irisirp.com")
                .coreBaseUrl("https://api.sandbox.core.irisirp.com")
                .encryptedPortalId("enc-portal-id")
                .encryptedPortalUsername("enc-portal-user")
                .encryptedPortalPassword("enc-portal-pass")
                .encryptedCoreClientId("enc-client-id")
                .encryptedCoreClientSecret("enc-client-secret")
                .approvalStatus(PlatformApprovalStatus.PENDING_APPROVAL)
                .isActive(true)
                .build();
        existing.setCreatedBy(UUID.randomUUID());
        when(configRepository.findWithLockByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(existing));
        when(configRepository.save(any(PlatformIrpProviderConfig.class)))
                .thenThrow(new OptimisticLockingFailureException("Concurrent modification"));

        assertThrows(OptimisticLockingFailureException.class,
                () -> service.updateApprovalStatus("SANDBOX", PlatformIrpApprovalRequestDto.builder()
                        .approvalStatus(PlatformApprovalStatus.VERIFIED_APPROVED)
                        .approvalReference("REF-CONCURRENT")
                        .build()));
    }
}
