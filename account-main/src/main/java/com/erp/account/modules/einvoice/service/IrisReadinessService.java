package com.erp.account.modules.einvoice.service;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.modules.einvoice.config.IrisEInvoiceProperties;
import com.erp.account.modules.einvoice.dto.IrisReadinessDto;
import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import com.erp.account.modules.einvoice.repository.PlatformIrpProviderConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Evaluates platform-level IRIS API Integrator readiness exclusively from the database
 * (platform_irp_provider_config). Never falls back to YAML credentials.
 */
@Service
@RequiredArgsConstructor
public class IrisReadinessService {

    private final IrisEInvoiceProperties irisProperties;
    private final EInvoiceCryptoService cryptoService;
    private final PlatformIrpProviderConfigRepository platformConfigRepository;

    @Transactional(readOnly = true)
    public boolean isPlatformIntegratorConfigured(String environment) {
        String normalizedEnv = normalizeEnvironment(environment);
        Optional<PlatformIrpProviderConfig> configOpt = platformConfigRepository
                .findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, normalizedEnv);
        return getMissingConfigurationFields(configOpt.orElse(null)).isEmpty();
    }

    @Transactional(readOnly = true)
    public IrisReadinessDto getReadiness(String environment) {
        String normalizedEnv = normalizeEnvironment(environment);
        PlatformIrpProviderConfig config = platformConfigRepository
                .findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, normalizedEnv)
                .orElse(null);

        List<String> missingFields = getMissingConfigurationFields(config);
        boolean configured = missingFields.isEmpty();
        boolean approved = config != null && config.getApprovalStatus() == PlatformApprovalStatus.VERIFIED_APPROVED;
        boolean ready = configured && approved;

        String statusCode;
        String message;
        if (!configured) {
            statusCode = "IRIS_PLATFORM_NOT_CONFIGURED";
            message = "Platform IRIS API Integrator credentials or master encryption key are not configured in database for " + normalizedEnv + ".";
        } else if (!approved) {
            statusCode = "IRIS_PLATFORM_INTEGRATOR_PENDING_APPROVAL";
            message = "Platform IRIS credentials are configured for " + normalizedEnv + ", but verified integrator approval is pending.";
        } else {
            statusCode = "IRIS_PLATFORM_READY";
            message = "Platform IRIS API Integrator is configured and approved for " + normalizedEnv + ".";
        }

        return IrisReadinessDto.builder()
                .environment(normalizedEnv)
                .configured(configured)
                .integratorApproved(approved)
                .readyForOnboarding(ready)
                .statusCode(statusCode)
                .message(message)
                .missingConfigurationFields(missingFields)
                .securityMasterKeyReference(irisProperties.getSecurityMasterKeyReference())
                .build();
    }

    private List<String> getMissingConfigurationFields(PlatformIrpProviderConfig cfg) {
        List<String> missing = new ArrayList<>();

        if (cfg == null || !StringUtils.hasText(cfg.getPortalBaseUrl())) {
            missing.add("portalBaseUrl");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getCoreBaseUrl())) {
            missing.add("coreBaseUrl");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getEncryptedPortalId())) {
            missing.add("portalId");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getEncryptedPortalUsername())) {
            missing.add("portalUsername");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getEncryptedPortalPassword())) {
            missing.add("portalPassword");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getEncryptedCoreClientId())) {
            missing.add("coreClientId");
        }
        if (cfg == null || !StringUtils.hasText(cfg.getEncryptedCoreClientSecret())) {
            missing.add("coreClientSecret");
        }
        if (!cryptoService.isMasterKeyConfigured()) {
            missing.add("erp.einvoice.security.master-key");
        }

        return missing;
    }

    private String normalizeEnvironment(String environment) {
        if (!StringUtils.hasText(environment)) {
            return "SANDBOX";
        }
        String normalized = environment.trim().toUpperCase();
        if (!"SANDBOX".equals(normalized) && !"PRODUCTION".equals(normalized)) {
            throw new BadRequestException("Invalid environment. Must be SANDBOX or PRODUCTION.", "INVALID_ENVIRONMENT");
        }
        return normalized;
    }
}
