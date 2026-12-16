package com.erp.account.modules.einvoice.service.impl;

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
import com.erp.account.modules.einvoice.service.PayloadSanitizer;
import com.erp.account.modules.einvoice.service.PlatformIrpConfigService;
import com.erp.account.security.CurrentUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformIrpConfigServiceImpl implements PlatformIrpConfigService {

    private final PlatformIrpProviderConfigRepository configRepository;
    private final PlatformIrpConfigAuditLogRepository auditLogRepository;
    private final EInvoiceCryptoService cryptoService;
    private final IrisEInvoiceProperties irisProperties;

    @Override
    @Transactional(readOnly = true)
    public PlatformIrpConfigResponseDto getConfig(String environment) {
        ensureSystemAdmin();
        String env = normalizeEnvironment(environment);
        return configRepository.findByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, env)
                .map(this::toMaskedDto)
                .orElseGet(() -> PlatformIrpConfigResponseDto.builder()
                        .provider(EInvoiceProviderType.IRIS_IRP)
                        .environment(env)
                        .portalBaseUrl(irisProperties.defaultPortalBaseUrl(env))
                        .coreBaseUrl(irisProperties.defaultCoreBaseUrl(env))
                        .configured(false)
                        .approvalStatus(PlatformApprovalStatus.NOT_CONFIGURED)
                        .isActive(false)
                        .build());
    }

    @Override
    @Transactional
    public PlatformIrpConfigResponseDto saveOrUpdateConfig(String environment, PlatformIrpConfigRequestDto request) {
        ensureSystemAdmin();
        ensureMasterKeyConfigured();
        String env = normalizeEnvironment(environment);

        PlatformIrpProviderConfig existing = findForUpdate(env)
                .orElse(null);

        boolean isCreate = (existing == null);
        UUID actorId = CurrentUserContext.getUserId();
        String actorName = resolveActorName();
        PlatformIrpProviderConfig config = isCreate
                ? PlatformIrpProviderConfig.builder()
                        .provider(EInvoiceProviderType.IRIS_IRP)
                        .environment(env)
                        .approvalStatus(PlatformApprovalStatus.NOT_CONFIGURED)
                        .isActive(true)
                        .build()
                : existing;

        if (isCreate) {
            config.setCreatedBy(actorId);
            config.setCreatedByUsername(actorName);
        }
        config.setUpdatedBy(actorId);
        config.setUpdatedByUsername(actorName);

        String prevStatus = config.getApprovalStatus().name();

        String portalBaseUrl = StringUtils.hasText(request.getPortalBaseUrl())
                ? request.getPortalBaseUrl().trim()
                : (StringUtils.hasText(config.getPortalBaseUrl()) ? config.getPortalBaseUrl() : irisProperties.defaultPortalBaseUrl(env));
        String coreBaseUrl = StringUtils.hasText(request.getCoreBaseUrl())
                ? request.getCoreBaseUrl().trim()
                : (StringUtils.hasText(config.getCoreBaseUrl()) ? config.getCoreBaseUrl() : irisProperties.defaultCoreBaseUrl(env));

        if (!StringUtils.hasText(portalBaseUrl) || !StringUtils.hasText(coreBaseUrl)) {
            throw new BadRequestException(
                    "Portal Base URL and Core Base URL are required for " + env,
                    "MISSING_IRIS_BASE_URLS"
            );
        }

        config.setPortalBaseUrl(portalBaseUrl);
        config.setCoreBaseUrl(coreBaseUrl);

        boolean credentialsChanged = false;
        if (StringUtils.hasText(request.getPortalId())) {
            config.setEncryptedPortalId(cryptoService.encrypt(request.getPortalId().trim()));
            credentialsChanged = true;
        }
        if (StringUtils.hasText(request.getPortalUsername())) {
            config.setEncryptedPortalUsername(cryptoService.encrypt(request.getPortalUsername().trim()));
            credentialsChanged = true;
        }
        if (StringUtils.hasText(request.getPortalPassword())) {
            config.setEncryptedPortalPassword(cryptoService.encrypt(request.getPortalPassword().trim()));
            credentialsChanged = true;
        }
        if (StringUtils.hasText(request.getCoreClientId())) {
            config.setEncryptedCoreClientId(cryptoService.encrypt(request.getCoreClientId().trim()));
            credentialsChanged = true;
        }
        if (StringUtils.hasText(request.getCoreClientSecret())) {
            config.setEncryptedCoreClientSecret(cryptoService.encrypt(request.getCoreClientSecret().trim()));
            credentialsChanged = true;
        }

        if (request.getIsActive() != null) {
            config.setIsActive(request.getIsActive());
        }

        if (isAllCredentialsConfigured(config)) {
            if (isCreate || credentialsChanged || config.getApprovalStatus() == PlatformApprovalStatus.NOT_CONFIGURED) {
                // Credential changes invalidate any prior approval and require two-person re-approval
                config.setApprovalStatus(PlatformApprovalStatus.PENDING_APPROVAL);
                config.setApprovalReference(null);
                config.setApprovedAt(null);
                config.setApprovedBy(null);
                config.setApprovedByName(null);
            }
        } else {
            config.setApprovalStatus(PlatformApprovalStatus.NOT_CONFIGURED);
            config.setApprovalReference(null);
            config.setApprovedAt(null);
            config.setApprovedBy(null);
            config.setApprovedByName(null);
        }

        PlatformIrpProviderConfig saved = configRepository.save(config);
        recordAudit(saved, isCreate ? "CREATED" : "UPDATED", prevStatus, saved.getApprovalStatus().name(),
                "Platform IRIS configuration saved for environment=" + env + ", credentialsChanged=" + credentialsChanged);

        return toMaskedDto(saved);
    }

    @Override
    @Transactional
    public PlatformIrpConfigResponseDto rotateCredentials(String environment, PlatformIrpRotateRequestDto request) {
        ensureSystemAdmin();
        ensureMasterKeyConfigured();
        String env = normalizeEnvironment(environment);

        PlatformIrpProviderConfig config = findForUpdate(env)
                .orElseThrow(() -> new BadRequestException(
                        "Platform IRIS configuration does not exist for environment: " + env,
                        "IRIS_PLATFORM_NOT_CONFIGURED"
                ));

        String prevStatus = config.getApprovalStatus().name();

        config.setEncryptedPortalId(rotateField(request != null ? request.getPortalId() : null, config.getEncryptedPortalId()));
        config.setEncryptedPortalUsername(rotateField(request != null ? request.getPortalUsername() : null, config.getEncryptedPortalUsername()));
        config.setEncryptedPortalPassword(rotateField(request != null ? request.getPortalPassword() : null, config.getEncryptedPortalPassword()));
        config.setEncryptedCoreClientId(rotateField(request != null ? request.getCoreClientId() : null, config.getEncryptedCoreClientId()));
        config.setEncryptedCoreClientSecret(rotateField(request != null ? request.getCoreClientSecret() : null, config.getEncryptedCoreClientSecret()));

        // Rotating credentials invalidates prior approval and requires two-person re-approval
        config.setApprovalStatus(PlatformApprovalStatus.PENDING_APPROVAL);
        config.setApprovalReference(null);
        config.setApprovedAt(null);
        config.setApprovedBy(null);
        config.setApprovedByName(null);
        config.setUpdatedBy(CurrentUserContext.getUserId());
        config.setUpdatedByUsername(resolveActorName());

        PlatformIrpProviderConfig saved = configRepository.save(config);
        String details = "Platform IRIS credentials rotated under keyVersion=" + cryptoService.getActiveKeyVersion()
                + (request != null && StringUtils.hasText(request.getRemarks()) ? "; remarks=" + request.getRemarks() : "");
        recordAudit(saved, "CREDENTIALS_ROTATED", prevStatus, saved.getApprovalStatus().name(), details);

        return toMaskedDto(saved);
    }

    @Override
    @Transactional
    public PlatformIrpConfigResponseDto updateApprovalStatus(String environment, PlatformIrpApprovalRequestDto request) {
        ensureSystemAdmin();
        UUID approverId = CurrentUserContext.getUserId();
        if (approverId == null) {
            throw new UnauthorizedException("Authenticated System Admin user ID is required for approval");
        }
        String env = normalizeEnvironment(environment);

        PlatformIrpProviderConfig config = findForUpdate(env)
                .orElseThrow(() -> new BadRequestException(
                        "Platform IRIS configuration does not exist for environment: " + env,
                        "IRIS_PLATFORM_NOT_CONFIGURED"
                ));

        PlatformApprovalStatus targetStatus = request.getApprovalStatus();
        if (targetStatus == PlatformApprovalStatus.VERIFIED_APPROVED) {
            if (!isAllCredentialsConfigured(config)) {
                throw new BadRequestException(
                        "Cannot mark IRIS platform as VERIFIED_APPROVED until all 5 platform credentials are configured.",
                        "IRIS_PLATFORM_NOT_CONFIGURED"
                );
            }
            if (config.getApprovalStatus() != PlatformApprovalStatus.PENDING_APPROVAL
                    && config.getApprovalStatus() != PlatformApprovalStatus.PENDING_VERIFICATION) {
                throw new BadRequestException(
                        "Configuration must be in PENDING_APPROVAL or PENDING_VERIFICATION state before approval.",
                        "INVALID_APPROVAL_TRANSITION"
                );
            }
            // Two-person control: creator or last updater cannot approve their own configuration
            if ((config.getCreatedBy() != null && config.getCreatedBy().equals(approverId))
                    || (config.getUpdatedBy() != null && config.getUpdatedBy().equals(approverId))) {
                throw new ForbiddenException(
                        "Two-person approval required: the configuration creator or last updater cannot approve their own configuration"
                );
            }
            if (!StringUtils.hasText(request.getApprovalReference())) {
                throw new BadRequestException(
                        "Cannot mark IRIS platform as VERIFIED_APPROVED without a mandatory approval reference.",
                        "VERIFIED_APPROVAL_RECORD_REQUIRED"
                );
            }
            config.setApprovalReference(request.getApprovalReference().trim());
            config.setApprovedBy(approverId);
            config.setApprovedByName(resolveActorName());
            config.setApprovedAt(LocalDateTime.now());
        } else if (targetStatus == PlatformApprovalStatus.REVOKED
                || targetStatus == PlatformApprovalStatus.PENDING_APPROVAL
                || targetStatus == PlatformApprovalStatus.PENDING_VERIFICATION) {
            config.setApprovedAt(null);
            config.setApprovedBy(null);
            config.setApprovedByName(null);
            if (targetStatus == PlatformApprovalStatus.REVOKED && StringUtils.hasText(request.getApprovalReference())) {
                config.setApprovalReference(request.getApprovalReference().trim());
            }
        } else if (targetStatus == PlatformApprovalStatus.NOT_CONFIGURED) {
            throw new BadRequestException("Cannot manually transition to NOT_CONFIGURED", "INVALID_APPROVAL_TRANSITION");
        }

        String prevStatus = config.getApprovalStatus().name();
        config.setApprovalStatus(targetStatus);
        PlatformIrpProviderConfig saved = configRepository.save(config);

        recordAudit(saved, "APPROVAL_UPDATED", prevStatus, saved.getApprovalStatus().name(),
                "Approval status updated; ref=" + saved.getApprovalReference()
                        + (StringUtils.hasText(request.getRemarks()) ? "; remarks=" + request.getRemarks() : ""));

        return toMaskedDto(saved);
    }

    private java.util.Optional<PlatformIrpProviderConfig> findForUpdate(String env) {
        java.util.Optional<PlatformIrpProviderConfig> locked =
                configRepository.findWithLockByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, env);
        if (locked != null && locked.isPresent()) {
            return locked;
        }
        return configRepository.findByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, env);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformIrpConfigAuditLog> getAuditLogs(String environment) {
        ensureSystemAdmin();
        return auditLogRepository.findByEnvironmentOrderByCreatedAtDesc(normalizeEnvironment(environment));
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformIrpResolvedConfig resolveActiveRuntimeConfig(String environment) {
        ensureMasterKeyConfigured();
        String env = normalizeEnvironment(environment);

        PlatformIrpProviderConfig config = configRepository
                .findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, env)
                .orElseThrow(() -> new BadRequestException(
                        "IRIS platform configuration is not configured or inactive in database for " + env,
                        "IRIS_PLATFORM_NOT_CONFIGURED"
                ));

        if (!isAllCredentialsConfigured(config)) {
            throw new BadRequestException(
                    "IRIS platform credentials are incomplete in database for " + env,
                    "IRIS_PLATFORM_NOT_CONFIGURED"
            );
        }
        if (config.getApprovalStatus() != PlatformApprovalStatus.VERIFIED_APPROVED) {
            throw new BadRequestException(
                    "IRIS platform integrator onboarding is not approved for " + env,
                    "IRIS_PLATFORM_NOT_APPROVED"
            );
        }

        return PlatformIrpResolvedConfig.builder()
                .environment(env)
                .portalBaseUrl(config.getPortalBaseUrl())
                .coreBaseUrl(config.getCoreBaseUrl())
                .portalId(cryptoService.decrypt(config.getEncryptedPortalId()))
                .portalUsername(cryptoService.decrypt(config.getEncryptedPortalUsername()))
                .portalPassword(cryptoService.decrypt(config.getEncryptedPortalPassword()))
                .coreClientId(cryptoService.decrypt(config.getEncryptedCoreClientId()))
                .coreClientSecret(cryptoService.decrypt(config.getEncryptedCoreClientSecret()))
                .build();
    }

    private String rotateField(String newPlaintext, String existingEncrypted) {
        if (StringUtils.hasText(newPlaintext)) {
            return cryptoService.encrypt(newPlaintext.trim());
        }
        if (StringUtils.hasText(existingEncrypted)) {
            String decrypted = cryptoService.decrypt(existingEncrypted);
            return cryptoService.encrypt(decrypted);
        }
        return existingEncrypted;
    }

    private boolean isAllCredentialsConfigured(PlatformIrpProviderConfig c) {
        return StringUtils.hasText(c.getPortalBaseUrl())
                && StringUtils.hasText(c.getCoreBaseUrl())
                && StringUtils.hasText(c.getEncryptedPortalId())
                && StringUtils.hasText(c.getEncryptedPortalUsername())
                && StringUtils.hasText(c.getEncryptedPortalPassword())
                && StringUtils.hasText(c.getEncryptedCoreClientId())
                && StringUtils.hasText(c.getEncryptedCoreClientSecret());
    }

    private PlatformIrpConfigResponseDto toMaskedDto(PlatformIrpProviderConfig c) {
        return PlatformIrpConfigResponseDto.builder()
                .id(c.getId())
                .provider(c.getProvider())
                .environment(c.getEnvironment())
                .portalBaseUrl(c.getPortalBaseUrl())
                .coreBaseUrl(c.getCoreBaseUrl())
                .hasPortalId(StringUtils.hasText(c.getEncryptedPortalId()))
                .maskedPortalId(safeMaskEncrypted(c.getEncryptedPortalId()))
                .hasPortalUsername(StringUtils.hasText(c.getEncryptedPortalUsername()))
                .maskedPortalUsername(safeMaskEncrypted(c.getEncryptedPortalUsername()))
                .hasPortalPassword(StringUtils.hasText(c.getEncryptedPortalPassword()))
                .hasCoreClientId(StringUtils.hasText(c.getEncryptedCoreClientId()))
                .maskedCoreClientId(safeMaskEncrypted(c.getEncryptedCoreClientId()))
                .hasCoreClientSecret(StringUtils.hasText(c.getEncryptedCoreClientSecret()))
                .configured(isAllCredentialsConfigured(c))
                .approvalStatus(c.getApprovalStatus())
                .approvalReference(c.getApprovalReference())
                .approvedByName(c.getApprovedByName())
                .approvedAt(c.getApprovedAt())
                .isActive(Boolean.TRUE.equals(c.getIsActive()))
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private String safeMaskEncrypted(String encryptedValue) {
        if (!StringUtils.hasText(encryptedValue)) {
            return "";
        }
        if (!cryptoService.isMasterKeyConfigured()) {
            return "********";
        }
        try {
            return cryptoService.mask(cryptoService.decrypt(encryptedValue));
        } catch (Exception e) {
            return "********";
        }
    }

    private void recordAudit(
            PlatformIrpProviderConfig config,
            String action,
            String prevStatus,
            String newStatus,
            String details) {
        String sanitized = PayloadSanitizer.sanitize(details);
        auditLogRepository.save(PlatformIrpConfigAuditLog.builder()
                .configId(config.getId())
                .provider(config.getProvider())
                .environment(config.getEnvironment())
                .action(action)
                .previousApprovalStatus(prevStatus)
                .newApprovalStatus(newStatus)
                .actorId(CurrentUserContext.getUserId())
                .actorName(resolveActorName())
                .sanitizedDetails(sanitized)
                .build());
        log.info("AUDIT | action={} | provider={} | env={} | prevStatus={} | newStatus={} | actor={}",
                action, config.getProvider(), config.getEnvironment(), prevStatus, newStatus, CurrentUserContext.getUserId());
    }

    private String resolveActorName() {
        return StringUtils.hasText(CurrentUserContext.getUserFullName())
                ? CurrentUserContext.getUserFullName()
                : CurrentUserContext.getUsername();
    }

    private void ensureSystemAdmin() {
        if (!CurrentUserContext.isAuthenticated()) {
            throw new UnauthorizedException("Authentication is required to access platform IRIS configuration");
        }
        if (!CurrentUserContext.isSystemAdmin()) {
            throw new ForbiddenException("Access denied: only System Admin can manage platform IRIS IRP configuration");
        }
    }

    private void ensureMasterKeyConfigured() {
        if (!cryptoService.isMasterKeyConfigured()) {
            throw new BadRequestException(
                    "Master encryption key ('erp.einvoice.security.master-key') is not configured.",
                    "MISSING_MASTER_KEY"
            );
        }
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
