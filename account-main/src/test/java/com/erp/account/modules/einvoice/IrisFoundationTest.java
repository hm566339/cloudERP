package com.erp.account.modules.einvoice;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.einvoice.config.IrisEInvoiceProperties;
import com.erp.account.modules.einvoice.dto.IrisReadinessDto;
import com.erp.account.modules.einvoice.entity.IrpGstinAuthorization;
import com.erp.account.modules.einvoice.entity.IrpOnboardingAuditLog;
import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.IrpAuthorizationStatus;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import com.erp.account.modules.einvoice.provider.IrisEInvoiceProvider;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceCanonicalPayload;
import com.erp.account.modules.einvoice.repository.IrpOnboardingAuditLogRepository;
import com.erp.account.modules.einvoice.repository.PlatformIrpProviderConfigRepository;
import com.erp.account.modules.einvoice.service.EInvoiceCryptoService;
import com.erp.account.modules.einvoice.service.IrisReadinessService;
import com.erp.account.modules.einvoice.service.IrpOnboardingAuditService;
import com.erp.account.modules.gst.entity.GstRegistration;
import com.erp.account.modules.gst.repository.GstRegistrationRepository;
import com.erp.account.security.CurrentUserContext;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IrisFoundationTest {

    @Mock
    private IrpOnboardingAuditLogRepository auditLogRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private GstRegistrationRepository gstRegistrationRepository;
    @Mock
    private PlatformIrpProviderConfigRepository platformConfigRepository;

    @AfterEach
    void tearDown() {
        CurrentUserContext.clearAll();
    }

    @Test
    @DisplayName("Sandbox and Production IRIS DB readiness are isolated and missing fields return field names only")
    void testReadiness_DbBackedSandboxProductionSeparation() {
        IrisEInvoiceProperties props = new IrisEInvoiceProperties();
        EInvoiceCryptoService crypto = new EInvoiceCryptoService("01234567890123456789012345678901");

        PlatformIrpProviderConfig sandboxCfg = PlatformIrpProviderConfig.builder()
                .provider(EInvoiceProviderType.IRIS_IRP)
                .environment("SANDBOX")
                .portalBaseUrl("https://api.sandbox.portal.irisirp.com")
                .coreBaseUrl("https://api.sandbox.core.irisirp.com")
                .encryptedPortalId(crypto.encrypt("sb-portal"))
                .encryptedPortalUsername(crypto.encrypt("sb-user"))
                .encryptedPortalPassword(crypto.encrypt("sb-secret-pass"))
                .encryptedCoreClientId(crypto.encrypt("sb-client"))
                .encryptedCoreClientSecret(crypto.encrypt("sb-client-secret"))
                .approvalStatus(PlatformApprovalStatus.PENDING_APPROVAL)
                .isActive(true)
                .build();

        when(platformConfigRepository.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(sandboxCfg));
        when(platformConfigRepository.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "PRODUCTION"))
                .thenReturn(Optional.empty());

        IrisReadinessService readinessService = new IrisReadinessService(props, crypto, platformConfigRepository);

        IrisReadinessDto sb = readinessService.getReadiness("SANDBOX");
        assertTrue(sb.isConfigured());
        assertFalse(sb.isIntegratorApproved());
        assertFalse(sb.isReadyForOnboarding());
        assertEquals("IRIS_PLATFORM_INTEGRATOR_PENDING_APPROVAL", sb.getStatusCode());
        assertTrue(sb.getMissingConfigurationFields().isEmpty());

        IrisReadinessDto prod = readinessService.getReadiness("PRODUCTION");
        assertFalse(prod.isConfigured());
        assertFalse(prod.isReadyForOnboarding());
        assertEquals("IRIS_PLATFORM_NOT_CONFIGURED", prod.getStatusCode());
        assertTrue(prod.getMissingConfigurationFields().contains("portalId"));
        assertTrue(prod.getMissingConfigurationFields().contains("coreClientSecret"));
        assertFalse(prod.toString().contains("sb-secret-pass"));
        assertFalse(prod.toString().contains("sb-client-secret"));
    }

    @Test
    @DisplayName("PlatformIrpProviderConfig toString excludes encrypted credentials")
    void testEntityToString_ExcludesSecrets() {
        PlatformIrpProviderConfig cfg = PlatformIrpProviderConfig.builder()
                .encryptedPortalPassword("ENC:v1:SecretPortal")
                .encryptedCoreClientSecret("ENC:v1:SecretCore")
                .build();

        String rendered = cfg.toString();
        assertFalse(rendered.contains("SecretPortal"));
        assertFalse(rendered.contains("SecretCore"));
    }

    @Test
    @DisplayName("Tenant and Company/GSTIN ownership enforced by IrpOnboardingAuditService")
    void testTenantAndGstinOwnershipValidation() {
        IrpOnboardingAuditService auditService = new IrpOnboardingAuditService(
                auditLogRepository, companyRepository, gstRegistrationRepository);

        UUID userOrgId = UUID.randomUUID();
        UUID otherOrgId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID otherCompanyId = UUID.randomUUID();
        UUID gstRegId = UUID.randomUUID();

        CurrentUserContext.setOrganizationId(userOrgId);
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(
                Company.builder().id(companyId).organizationId(otherOrgId).build()));

        assertThrows(ForbiddenException.class,
                () -> auditService.validateTenantAndGstinOwnership(companyId, gstRegId));

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(
                Company.builder().id(companyId).organizationId(userOrgId).build()));
        GstRegistration foreignReg = GstRegistration.builder().id(gstRegId).companyId(otherCompanyId).build();
        foreignReg.setIsDeleted(false);
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(foreignReg));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> auditService.validateTenantAndGstinOwnership(companyId, gstRegId));
        assertEquals("INVALID_GST_REGISTRATION", ex.getErrorCode());

        foreignReg.setCompanyId(companyId);
        UUID resolvedOrg = auditService.validateTenantAndGstinOwnership(companyId, gstRegId);
        assertEquals(userOrgId, resolvedOrg);
    }

    @Test
    @DisplayName("Onboarding audit log redacts OTP, passwords, and tokens")
    void testOnboardingAuditRedactsSecrets() {
        IrpOnboardingAuditService auditService = new IrpOnboardingAuditService(
                auditLogRepository, companyRepository, gstRegistrationRepository);
        when(auditLogRepository.save(any(IrpOnboardingAuditLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        IrpGstinAuthorization auth = IrpGstinAuthorization.builder()
                .id(UUID.randomUUID())
                .organizationId(UUID.randomUUID())
                .companyId(UUID.randomUUID())
                .gstRegistrationId(UUID.randomUUID())
                .environment("SANDBOX")
                .authorizationStatus(IrpAuthorizationStatus.OTP_SENT)
                .build();

        IrpOnboardingAuditLog logEntry = auditService.recordEvent(
                auth,
                "OTP_REQUESTED",
                "NOT_STARTED",
                "OTP_SENT",
                "{\"otp\":\"998877\",\"irpApiPassword\":\"Pass#123\",\"authToken\":\"jwt-secret\"}",
                null
        );

        assertFalse(logEntry.getSanitizedDetails().contains("998877"));
        assertFalse(logEntry.getSanitizedDetails().contains("Pass#123"));
        assertFalse(logEntry.getSanitizedDetails().contains("jwt-secret"));
        verify(auditLogRepository).save(any(IrpOnboardingAuditLog.class));
    }

    @Test
    @DisplayName("IrpGstinAuthorization defines unique constraint and IrisEInvoiceProvider skeleton does not make HTTP calls")
    void testEntityConstraintAndProviderSkeleton() {
        Table table = IrpGstinAuthorization.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("irp_gstin_authorization", table.name());
        UniqueConstraint[] constraints = table.uniqueConstraints();
        assertEquals(1, constraints.length);
        assertEquals("uq_irp_auth_company_gstin_provider_env", constraints[0].name());
        assertArrayEquals(
                new String[]{"company_id", "gst_registration_id", "provider", "environment"},
                constraints[0].columnNames()
        );

        IrisEInvoiceProvider provider = new IrisEInvoiceProvider();
        assertEquals(EInvoiceProviderType.IRIS_IRP, provider.getProviderType());
        var res = provider.generateIrn(null, new EInvoiceCanonicalPayload());
        assertFalse(res.isSuccess());
        assertEquals("IRIS_PROVIDER_NOT_IMPLEMENTED", res.getErrorCode());
    }
}
