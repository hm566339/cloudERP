package com.erp.account.modules.einvoice.service.impl;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ConflictException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.common.exception.ResourceNotFoundException;
import com.erp.account.common.exception.UnauthorizedException;
import com.erp.account.enums.EinvoiceStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.einvoice.config.EInvoiceRabbitMqProperties;
import com.erp.account.modules.einvoice.dto.*;
import com.erp.account.modules.einvoice.entity.CompanyEInvoiceConfig;
import com.erp.account.modules.einvoice.entity.EInvoiceAuditLog;
import com.erp.account.modules.einvoice.entity.EInvoiceJob;
import com.erp.account.modules.einvoice.entity.EInvoiceOutbox;
import com.erp.account.modules.einvoice.entity.OrganizationEInvoiceSetting;
import com.erp.account.modules.einvoice.enums.EInvoiceAction;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.provider.EInvoiceProvider;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceCancelResult;
import com.erp.account.modules.einvoice.provider.dto.EInvoiceProviderResult;
import com.erp.account.modules.einvoice.repository.CompanyEInvoiceConfigRepository;
import com.erp.account.modules.einvoice.repository.EInvoiceAuditLogRepository;
import com.erp.account.modules.einvoice.repository.EInvoiceJobRepository;
import com.erp.account.modules.einvoice.repository.EInvoiceOutboxRepository;
import com.erp.account.modules.einvoice.repository.OrganizationEInvoiceSettingRepository;
import com.erp.account.modules.einvoice.service.EInvoiceCryptoService;
import com.erp.account.modules.einvoice.service.EInvoiceOutboxPublisher;
import com.erp.account.modules.einvoice.service.EInvoiceService;
import com.erp.account.modules.einvoice.service.EInvoiceValidator;
import com.erp.account.modules.einvoice.service.PayloadSanitizer;
import com.erp.account.modules.gst.entity.GstRegistration;
import com.erp.account.modules.gst.repository.GstRegistrationRepository;
import com.erp.account.modules.salesinvoice.entity.SalesInvoice;
import com.erp.account.modules.salesinvoice.repository.SalesInvoiceRepository;
import com.erp.account.security.CurrentUserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class EInvoiceServiceImpl implements EInvoiceService {

    private static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{8,64}$");

    private final SalesInvoiceRepository salesInvoiceRepository;
    private final GstRegistrationRepository gstRegistrationRepository;
    private final EInvoiceJobRepository jobRepository;
    private final EInvoiceAuditLogRepository auditLogRepository;
    private final EInvoiceOutboxRepository outboxRepository;
    private final CompanyEInvoiceConfigRepository configRepository;
    private final EInvoiceValidator validator;
    private final EInvoiceOutboxPublisher outboxPublisher;
    private final EInvoiceRabbitMqProperties rabbitMqProperties;
    private final EInvoiceCryptoService cryptoService;
    private final List<EInvoiceProvider> providers;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private OrganizationEInvoiceSettingRepository organizationSettingRepository;

    @Autowired(required = false)
    private CompanyRepository companyRepository;

    public void setOrganizationSettingRepository(OrganizationEInvoiceSettingRepository organizationSettingRepository) {
        this.organizationSettingRepository = organizationSettingRepository;
    }

    public void setCompanyRepository(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Override
    @Transactional
    public EInvoiceJobResponseDto requestGeneration(UUID invoiceId, EInvoiceGenerateRequestDto request, UUID companyId) {
        ensureOrganizationEInvoiceEnabled(companyId);

        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .filter(inv -> inv.getCompanyId().equals(companyId) && !inv.getIsDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Sales invoice not found or not accessible"));

        // 1. Already generated check: Idempotent return if IRN is already generated
        if (invoice.getEinvoiceStatus() == EinvoiceStatus.GENERATED && StringUtils.hasText(invoice.getIrn())) {
            log.info("Invoice {} already has generated IRN {}. Returning current status.", invoice.getInvoiceNumber(), invoice.getIrn());
            return jobRepository.findFirstByInvoiceIdAndCompanyIdOrderByCreatedAtDesc(invoice.getId(), companyId)
                    .map(this::mapJobToDto)
                    .orElseGet(() -> EInvoiceJobResponseDto.builder()
                            .invoiceId(invoice.getId())
                            .companyId(companyId)
                            .status(EinvoiceStatus.GENERATED)
                            .irn(invoice.getIrn())
                            .ackNumber(invoice.getAckNo())
                            .ackDate(invoice.getAckDate())
                            .isMock(Boolean.TRUE.equals(invoice.getIsMockEinvoice()))
                            .build());
        }

        // 2. Active in-flight job check: prevent concurrent duplicate jobs for the same sales invoice
        var activeJob = jobRepository.findFirstByCompanyIdAndInvoiceIdAndStatusIn(
                companyId, invoice.getId(), List.of(EinvoiceStatus.QUEUED, EinvoiceStatus.PROCESSING)
        );
        if (activeJob.isPresent()) {
            log.info("Invoice {} already has an active e-Invoice job {}. Intercepting duplicate request.", invoice.getId(), activeJob.get().getId());
            return mapJobToDto(activeJob.get());
        }

        UUID reqGstId = request != null ? request.getGstRegistrationId() : null;
        GstRegistration supplierReg = validator.validateEligibilityAndResolveGstin(invoice, reqGstId);

        // Associate invoice with supplier GST registration if not already linked
        if (invoice.getGstRegistrationId() == null) {
            invoice.setGstRegistrationId(supplierReg.getId());
        }

        // Idempotency key handling: Validate client key format or generate deterministic stable key
        String idempotencyKey;
        if (request != null && StringUtils.hasText(request.getIdempotencyKey())) {
            String candidateKey = request.getIdempotencyKey().trim();
            if (!IDEMPOTENCY_KEY_PATTERN.matcher(candidateKey).matches()) {
                throw new BadRequestException("Invalid idempotencyKey format. Must be 8 to 64 alphanumeric characters, underscores, or hyphens.", "INVALID_IDEMPOTENCY_KEY");
            }
            idempotencyKey = candidateKey;
        } else {
            // Stable deterministic key: Scoped to tenant, invoice, and generation action (NO timestamps)
            idempotencyKey = "EINVOICE:GEN:" + companyId + ":" + invoice.getId();
        }

        String requestedEnv = request != null ? request.getEnvironment() : null;
        CompanyEInvoiceConfig activeConfig = resolveConfig(companyId, supplierReg.getId(), requestedEnv);
        EInvoiceProviderType resolvedProviderType = activeConfig != null && activeConfig.getProviderName() != null
                ? activeConfig.getProviderName()
                : EInvoiceProviderType.MOCK;
        String resolvedEnv = activeConfig != null
                ? activeConfig.getEnvironment()
                : (StringUtils.hasText(requestedEnv) ? normalizeEnvironment(requestedEnv) : null);

        // Check if job already exists with same idempotency key for this tenant
        var existingJobOpt = jobRepository.findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey);
        if (existingJobOpt.isPresent()) {
            EInvoiceJob existingJob = existingJobOpt.get();
            if (existingJob.getStatus() == EinvoiceStatus.QUEUED ||
                existingJob.getStatus() == EinvoiceStatus.PROCESSING ||
                existingJob.getStatus() == EinvoiceStatus.GENERATED ||
                existingJob.getStatus() == EinvoiceStatus.RECONCILIATION_REQUIRED) {
                log.info("Duplicate e-Invoice generation request intercepted by idempotency key: {}", idempotencyKey);
                return mapJobToDto(existingJob);
            } else if (existingJob.getStatus() == EinvoiceStatus.FAILED) {
                // Safe retry: Re-queue previously failed job rather than violating DB unique constraint
                log.info("Re-queueing previously failed e-Invoice job {} for idempotency key: {}", existingJob.getId(), idempotencyKey);
                existingJob.setStatus(EinvoiceStatus.QUEUED);
                existingJob.setRetryCount(0);
                existingJob.setFailureReason(null);
                existingJob.setIsMock(resolvedProviderType == EInvoiceProviderType.MOCK);
                existingJob = jobRepository.save(existingJob);

                invoice.setEinvoiceStatus(EinvoiceStatus.QUEUED);
                invoice.setEinvoiceFailureReason(null);
                salesInvoiceRepository.save(invoice);

                dispatchOutboxMessage(existingJob, invoice, supplierReg, idempotencyKey, companyId, resolvedProviderType.name(), resolvedEnv);
                return mapJobToDto(existingJob);
            }
        }

        // 1. Create Job record
        EInvoiceJob job = EInvoiceJob.builder()
                .companyId(companyId)
                .invoiceId(invoice.getId())
                .gstRegistrationId(supplierReg.getId())
                .status(EinvoiceStatus.QUEUED)
                .idempotencyKey(idempotencyKey)
                .retryCount(0)
                .maxRetries(3)
                .isMock(resolvedProviderType == EInvoiceProviderType.MOCK)
                .build();
        job = jobRepository.save(job);

        // 2. Update Invoice e-Invoice status to QUEUED
        invoice.setEinvoiceStatus(EinvoiceStatus.QUEUED);
        invoice.setEinvoiceFailureReason(null);
        salesInvoiceRepository.save(invoice);

        // 3. Dispatch outbox
        dispatchOutboxMessage(job, invoice, supplierReg, idempotencyKey, companyId, resolvedProviderType.name(), resolvedEnv);

        return mapJobToDto(job);
    }

    private void dispatchOutboxMessage(EInvoiceJob job, SalesInvoice invoice, GstRegistration supplierReg, String idempotencyKey, UUID companyId, String providerName, String environment) {
        EInvoiceQueueMessage queueMessage = EInvoiceQueueMessage.builder()
                .jobId(job.getId())
                .companyId(companyId)
                .invoiceId(invoice.getId())
                .gstRegistrationId(supplierReg.getId())
                .idempotencyKey(idempotencyKey)
                .environment(environment)
                .attempt(1)
                .timestamp(LocalDateTime.now())
                .build();

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(queueMessage);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize e-Invoice queue message", e);
        }

        EInvoiceOutbox outbox = EInvoiceOutbox.builder()
                .jobId(job.getId())
                .companyId(companyId)
                .invoiceId(invoice.getId())
                .payload(payloadJson)
                .exchange(rabbitMqProperties.getExchange())
                .routingKey(rabbitMqProperties.getRoutingKey())
                .status("PENDING")
                .retryCount(0)
                .build();
        outbox = outboxRepository.save(outbox);

        auditLogRepository.save(EInvoiceAuditLog.builder()
                .jobId(job.getId())
                .companyId(companyId)
                .invoiceId(invoice.getId())
                .action(EInvoiceAction.QUEUED)
                .provider(providerName)
                .requestPayload(PayloadSanitizer.sanitize(payloadJson))
                .build());

        outboxPublisher.publishImmediately(outbox, queueMessage);
    }

    @Override
    @Transactional(readOnly = true)
    public EInvoiceStatusResponseDto getInvoiceStatus(UUID invoiceId, UUID companyId) {
        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .filter(inv -> inv.getCompanyId().equals(companyId) && !inv.getIsDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Sales invoice not found"));

        var latestJob = jobRepository.findFirstByInvoiceIdAndCompanyIdOrderByCreatedAtDesc(invoiceId, companyId);

        return EInvoiceStatusResponseDto.builder()
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .einvoiceStatus(invoice.getEinvoiceStatus() != null ? invoice.getEinvoiceStatus() : EinvoiceStatus.NOT_REQUESTED)
                .irn(invoice.getIrn())
                .ackNumber(invoice.getAckNo())
                .ackDate(invoice.getAckDate())
                .signedQrCode(invoice.getSignedQrCode())
                .isMockEinvoice(invoice.getIsMockEinvoice() != null && invoice.getIsMockEinvoice())
                .failureReason(invoice.getEinvoiceFailureReason())
                .latestJobId(latestJob.map(EInvoiceJob::getId).orElse(null))
                .lastUpdated(invoice.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EInvoiceJobResponseDto getJob(UUID jobId, UUID companyId) {
        EInvoiceJob job = jobRepository.findByIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("e-Invoice job not found"));
        return mapJobToDto(job);
    }

    @Override
    @Transactional
    public EInvoiceStatusResponseDto cancelEInvoice(UUID invoiceId, EInvoiceCancelRequestDto request, UUID companyId, String environment) {
        ensureOrganizationEInvoiceEnabled(companyId);

        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .filter(inv -> inv.getCompanyId().equals(companyId) && !inv.getIsDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Sales invoice not found"));

        if (invoice.getEinvoiceStatus() != EinvoiceStatus.GENERATED || !StringUtils.hasText(invoice.getIrn())) {
            throw new BadRequestException("Invoice does not have a generated IRN to cancel", "INVALID_CANCEL_STATE");
        }

        String requestedEnv = resolveRequestedEnvironment(environment, request != null ? request.getEnvironment() : null);
        CompanyEInvoiceConfig config = resolveConfigForInvoiceMutation(invoice, companyId, requestedEnv, false);
        EInvoiceProvider provider = resolveProvider(config != null ? config.getProviderName() : EInvoiceProviderType.MOCK);

        EInvoiceCancelResult cancelResult = provider.cancelIrn(
                config,
                invoice.getIrn(),
                request.getCancelReason(),
                request.getRemarks()
        );

        if (!cancelResult.isSuccess()) {
            throw new BadRequestException("e-Invoice cancellation failed: " + cancelResult.getErrorMessage(), "CANCELLATION_FAILED");
        }

        invoice.setEinvoiceStatus(EinvoiceStatus.CANCELLED);
        salesInvoiceRepository.save(invoice);

        auditLogRepository.save(EInvoiceAuditLog.builder()
                .companyId(companyId)
                .invoiceId(invoice.getId())
                .action(EInvoiceAction.CANCEL)
                .provider(provider.getProviderType().name())
                .requestPayload(PayloadSanitizer.sanitize(cancelResult.getRawRequest()))
                .responsePayload(PayloadSanitizer.sanitize(cancelResult.getRawResponse()))
                .executionDurationMs(cancelResult.getExecutionDurationMs())
                .build());

        return getInvoiceStatus(invoiceId, companyId);
    }

    @Override
    @Transactional
    public EInvoiceStatusResponseDto reconcileStatus(UUID invoiceId, UUID companyId, String environment) {
        ensureOrganizationEInvoiceEnabled(companyId);

        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .filter(inv -> inv.getCompanyId().equals(companyId) && !inv.getIsDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Sales invoice not found"));

        if (!StringUtils.hasText(invoice.getIrn())) {
            throw new BadRequestException("Cannot reconcile invoice without an existing or pending IRN reference", "NO_IRN");
        }

        CompanyEInvoiceConfig config = resolveConfigForInvoiceMutation(invoice, companyId, environment, true);
        EInvoiceProvider provider = resolveProvider(config != null ? config.getProviderName() : EInvoiceProviderType.MOCK);

        EInvoiceProviderResult result = provider.getIrnDetails(config, invoice.getIrn());
        if (result.isSuccess()) {
            invoice.setEinvoiceStatus(EinvoiceStatus.GENERATED);
            invoice.setAckNo(result.getAckNumber());
            invoice.setAckDate(result.getAckDate());
            invoice.setSignedQrCode(result.getSignedQrCode());
            invoice.setSignedInvoice(result.getSignedInvoice());
            invoice.setEinvoiceFailureReason(null);
            salesInvoiceRepository.save(invoice);

            auditLogRepository.save(EInvoiceAuditLog.builder()
                    .companyId(companyId)
                    .invoiceId(invoice.getId())
                    .action(EInvoiceAction.RECONCILE)
                    .provider(provider.getProviderType().name())
                    .responsePayload(PayloadSanitizer.sanitize(result.getRawResponse()))
                    .executionDurationMs(result.getExecutionDurationMs())
                    .build());
        }

        return getInvoiceStatus(invoiceId, companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyEInvoiceConfigDto getConfig(UUID companyId, UUID gstRegistrationId) {
        return getConfig(companyId, gstRegistrationId, "SANDBOX");
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyEInvoiceConfigDto getConfig(UUID companyId, UUID gstRegistrationId, String environment) {
        resolveOrganizationId(companyId);
        if (gstRegistrationId == null) {
            throw new BadRequestException("GST registration ID is mandatory", "MISSING_GST_REGISTRATION_ID");
        }
        gstRegistrationRepository.findById(gstRegistrationId)
                .filter(reg -> reg.getCompanyId().equals(companyId) && !Boolean.TRUE.equals(reg.getIsDeleted()))
                .orElseThrow(() -> new BadRequestException(
                        "GST registration not found or does not belong to company: " + gstRegistrationId,
                        "INVALID_GST_REGISTRATION"
                ));

        String normalizedEnv = normalizeEnvironment(environment);
        Optional<CompanyEInvoiceConfig> envConfig = configRepository
                .findByCompanyIdAndGstRegistrationIdAndEnvironment(companyId, gstRegistrationId, normalizedEnv);
        if (envConfig.isPresent()) {
            return mapConfigToDto(envConfig.get());
        }
        return CompanyEInvoiceConfigDto.builder()
                .companyId(companyId)
                .gstRegistrationId(gstRegistrationId)
                .providerName("PRODUCTION".equals(normalizedEnv) ? EInvoiceProviderType.NIC_DIRECT : EInvoiceProviderType.MOCK)
                .environment(normalizedEnv)
                .isActive(false)
                .autoGenerateOnApproval(false)
                .build();
    }

    @Override
    @Transactional
    public CompanyEInvoiceConfigDto saveConfig(CompanyEInvoiceConfigDto dto, UUID companyId) {
        resolveOrganizationId(companyId);
        ensureOrganizationEInvoiceEnabled(companyId);

        if (dto.getGstRegistrationId() == null) {
            throw new BadRequestException("GST registration ID is mandatory", "MISSING_GST_REGISTRATION_ID");
        }

        // Validate tenant ownership of the GST registration
        gstRegistrationRepository.findById(dto.getGstRegistrationId())
                .filter(reg -> reg.getCompanyId().equals(companyId) && !Boolean.TRUE.equals(reg.getIsDeleted()))
                .orElseThrow(() -> new BadRequestException(
                        "GST registration not found or does not belong to company: " + dto.getGstRegistrationId(),
                        "INVALID_GST_REGISTRATION"
                ));

        String normalizedEnv = normalizeEnvironment(dto.getEnvironment());
        EInvoiceProviderType provider = dto.getProviderName();
        if (provider == null) {
            provider = "PRODUCTION".equals(normalizedEnv)
                    ? EInvoiceProviderType.NIC_DIRECT
                    : EInvoiceProviderType.MOCK;
        }

        // Security check: Live provider requires active master key configuration
        if (provider != EInvoiceProviderType.MOCK) {
            if (!cryptoService.isMasterKeyConfigured()) {
                throw new BadRequestException(
                        "Cannot configure live provider " + provider + ": Master encryption key is not configured. Supply 'erp.einvoice.security.master-key' first.",
                        "MISSING_MASTER_KEY"
                );
            }
            if (!StringUtils.hasText(dto.getClientId()) || !StringUtils.hasText(dto.getPortalUsername())) {
                throw new BadRequestException(
                        "Client ID and Portal Username are mandatory for live provider configuration.",
                        "MISSING_CREDENTIALS"
                );
            }
        }

        CompanyEInvoiceConfig config = configRepository
                .findByCompanyIdAndGstRegistrationIdAndEnvironment(companyId, dto.getGstRegistrationId(), normalizedEnv)
                .orElse(CompanyEInvoiceConfig.builder()
                        .companyId(companyId)
                        .gstRegistrationId(dto.getGstRegistrationId())
                        .environment(normalizedEnv)
                        .build());

        config.setProviderName(provider);
        config.setEnvironment(normalizedEnv);
        config.setClientId(dto.getClientId());
        config.setPortalUsername(dto.getPortalUsername());
        config.setAutoGenerateOnApproval(dto.isAutoGenerateOnApproval());
        config.setIsActive(dto.isActive());

        // Authenticated AES-256-GCM encryption of credentials at rest
        if (StringUtils.hasText(dto.getClientSecret())) {
            config.setEncryptedClientSecret(cryptoService.encrypt(dto.getClientSecret().trim()));
        }
        if (StringUtils.hasText(dto.getPortalPassword())) {
            config.setEncryptedPortalPassword(cryptoService.encrypt(dto.getPortalPassword().trim()));
        }

        config = configRepository.save(config);
        log.info("E-Invoice provider config saved | companyId={} | gstRegistrationId={} | environment={} | provider={} | active={}",
                companyId, dto.getGstRegistrationId(), normalizedEnv, config.getProviderName(), config.getIsActive());
        return mapConfigToDto(config);
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationEInvoiceSettingDto getOrganizationSetting(UUID companyId) {
        UUID organizationId = resolveOrganizationId(companyId);
        if (organizationSettingRepository == null) {
            return OrganizationEInvoiceSettingDto.builder()
                    .organizationId(organizationId)
                    .einvoiceEnabled(false)
                    .build();
        }
        return organizationSettingRepository.findByOrganizationId(organizationId)
                .map(this::mapOrgSettingToDto)
                .orElseGet(() -> OrganizationEInvoiceSettingDto.builder()
                        .organizationId(organizationId)
                        .einvoiceEnabled(false)
                        .build());
    }

    @Override
    @Transactional
    public OrganizationEInvoiceSettingDto updateOrganizationSetting(UUID companyId, boolean enabled, String reason) {
        ensureCanManageOrganizationSetting();
        UUID organizationId = resolveOrganizationId(companyId);
        if (organizationSettingRepository == null) {
            throw new IllegalStateException("OrganizationEInvoiceSettingRepository is not configured");
        }

        UUID actorId = CurrentUserContext.getUserId();
        String actorName = StringUtils.hasText(CurrentUserContext.getUserFullName())
                ? CurrentUserContext.getUserFullName()
                : CurrentUserContext.getUsername();

        OrganizationEInvoiceSetting setting = organizationSettingRepository.findByOrganizationId(organizationId)
                .orElseGet(() -> OrganizationEInvoiceSetting.builder()
                        .organizationId(organizationId)
                        .einvoiceEnabled(false)
                        .build());

        boolean previous = Boolean.TRUE.equals(setting.getEinvoiceEnabled());
        setting.setEinvoiceEnabled(enabled);
        setting.setUpdatedBy(actorId);
        setting.setUpdatedByName(actorName);

        OrganizationEInvoiceSetting saved;
        try {
            saved = organizationSettingRepository.save(setting);
        } catch (DataIntegrityViolationException ex) {
            OrganizationEInvoiceSetting existing = organizationSettingRepository.findByOrganizationId(organizationId)
                    .orElseThrow(() -> ex);
            existing.setEinvoiceEnabled(enabled);
            existing.setUpdatedBy(actorId);
            existing.setUpdatedByName(actorName);
            saved = organizationSettingRepository.save(existing);
        }

        EInvoiceAction action = enabled ? EInvoiceAction.ORG_ENABLED : EInvoiceAction.ORG_DISABLED;
        log.info("AUDIT | action={} | organizationId={} | companyId={} | previous={} | enabled={} | actorId={} | actorName={} | reason={}",
                action, organizationId, companyId, previous, enabled, actorId, actorName, reason);

        return mapOrgSettingToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOrganizationEInvoiceEnabled(UUID companyId) {
        UUID organizationId = resolveOrganizationId(companyId);
        if (organizationSettingRepository == null || organizationId == null) {
            return false;
        }
        return organizationSettingRepository.findByOrganizationId(organizationId)
                .map(s -> Boolean.TRUE.equals(s.getEinvoiceEnabled()))
                .orElse(false);
    }

    private void ensureOrganizationEInvoiceEnabled(UUID companyId) {
        if (!isOrganizationEInvoiceEnabled(companyId)) {
            throw new BadRequestException(
                    "E-Invoice is disabled for this organization. Enable it in Account Settings -> Tax & Compliance.",
                    "EINVOICE_DISABLED"
            );
        }
    }

    private UUID resolveOrganizationId(UUID companyId) {
        UUID contextOrgId = CurrentUserContext.getOrganizationId();
        if (companyRepository != null && companyId != null) {
            Optional<UUID> companyOrgOpt = companyRepository.findById(companyId)
                    .map(Company::getOrganizationId);
            if (companyOrgOpt.isPresent()) {
                UUID companyOrgId = companyOrgOpt.get();
                if (contextOrgId != null && !CurrentUserContext.isSystemAdmin() && !companyOrgId.equals(contextOrgId)) {
                    throw new ForbiddenException("Access denied: company does not belong to the active organization");
                }
                return companyOrgId;
            }
        }
        if (contextOrgId != null) {
            return contextOrgId;
        }
        return companyId;
    }

    private void ensureCanManageOrganizationSetting() {
        if (!CurrentUserContext.isAuthenticated()) {
            throw new UnauthorizedException("Authentication is required to update E-Invoice organization settings");
        }
        if (CurrentUserContext.isSystemAdmin() || CurrentUserContext.isOwner()) {
            return;
        }
        String role = CurrentUserContext.getUserRole();
        if (StringUtils.hasText(role)) {
            String normalized = role.trim().toUpperCase();
            if ("OWNER".equals(normalized)
                    || "ORGANIZATION_OWNER".equals(normalized)
                    || "ORG_OWNER".equals(normalized)
                    || "ADMIN".equals(normalized)
                    || "SYSTEM_ADMIN".equals(normalized)) {
                return;
            }
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getAuthorities() != null) {
            boolean hasSettingsPermission = authentication.getAuthorities().stream()
                    .map(a -> a.getAuthority() != null ? a.getAuthority().trim().toUpperCase() : "")
                    .anyMatch(auth -> auth.equals("SETTINGS")
                            || auth.equals("SETTINGS:UPDATE")
                            || auth.equals("SETTINGS:WRITE")
                            || auth.equals("SETTINGS:MANAGE"));
            if (hasSettingsPermission) {
                return;
            }
        }
        throw new ForbiddenException("Only organization owners, administrators, or users with SETTINGS permission can update E-Invoice organization settings");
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

    private OrganizationEInvoiceSettingDto mapOrgSettingToDto(OrganizationEInvoiceSetting setting) {
        return OrganizationEInvoiceSettingDto.builder()
                .organizationId(setting.getOrganizationId())
                .einvoiceEnabled(Boolean.TRUE.equals(setting.getEinvoiceEnabled()))
                .version(setting.getVersion())
                .updatedBy(setting.getUpdatedBy())
                .updatedByName(setting.getUpdatedByName())
                .updatedAt(setting.getUpdatedAt())
                .build();
    }

    private String resolveRequestedEnvironment(String paramEnv, String bodyEnv) {
        String normalizedParam = StringUtils.hasText(paramEnv) ? normalizeEnvironment(paramEnv) : null;
        String normalizedBody = StringUtils.hasText(bodyEnv) ? normalizeEnvironment(bodyEnv) : null;
        if (normalizedParam != null && normalizedBody != null && !normalizedParam.equals(normalizedBody)) {
            throw new BadRequestException(
                    "Conflicting environment values specified (" + normalizedParam + " vs " + normalizedBody + ")",
                    "ENVIRONMENT_MISMATCH"
            );
        }
        return normalizedParam != null ? normalizedParam : normalizedBody;
    }

    private CompanyEInvoiceConfig resolveConfigForInvoiceMutation(
            SalesInvoice invoice,
            UUID companyId,
            String requestedEnvironment,
            boolean requireDeterminableForLive) {
        String normalizedReqEnv = StringUtils.hasText(requestedEnvironment)
                ? normalizeEnvironment(requestedEnvironment)
                : null;
        String recordedEnv = resolveRecordedEnvironment(invoice.getId(), companyId);

        if (normalizedReqEnv != null && recordedEnv != null && !normalizedReqEnv.equals(recordedEnv)) {
            throw new BadRequestException(
                    "Environment mismatch: original IRN was processed in " + recordedEnv + ", cannot execute in " + normalizedReqEnv,
                    "ENVIRONMENT_MISMATCH"
            );
        }

        String effectiveEnv = normalizedReqEnv != null ? normalizedReqEnv : recordedEnv;
        if (effectiveEnv != null) {
            return resolveConfig(companyId, invoice.getGstRegistrationId(), effectiveEnv);
        }

        if (requireDeterminableForLive) {
            List<CompanyEInvoiceConfig> activeConfigs = invoice.getGstRegistrationId() != null
                    ? configRepository.findAllByCompanyIdAndGstRegistrationIdAndIsActiveTrue(companyId, invoice.getGstRegistrationId())
                    : List.of();
            if ((activeConfigs == null || activeConfigs.isEmpty()) && Boolean.TRUE.equals(invoice.getIsMockEinvoice())) {
                return null;
            }
            throw new BadRequestException(
                    "Original E-Invoice environment cannot be determined safely. Specify environment explicitly or resolve manually.",
                    "ENVIRONMENT_UNDETERMINED"
            );
        }

        return resolveConfig(companyId, invoice.getGstRegistrationId(), null);
    }

    private String resolveRecordedEnvironment(UUID invoiceId, UUID companyId) {
        Optional<EInvoiceOutbox> outboxOpt = outboxRepository.findFirstByInvoiceIdAndCompanyIdOrderByCreatedAtDesc(invoiceId, companyId);
        if (outboxOpt.isPresent()) {
            String env = extractEnvironmentFromPayload(outboxOpt.get().getPayload());
            if (env != null) {
                return env;
            }
        }
        Optional<EInvoiceJob> jobOpt = jobRepository.findFirstByInvoiceIdAndCompanyIdOrderByCreatedAtDesc(invoiceId, companyId);
        if (jobOpt.isPresent()) {
            Optional<EInvoiceOutbox> jobOutboxOpt = outboxRepository.findFirstByJobIdOrderByCreatedAtDesc(jobOpt.get().getId());
            if (jobOutboxOpt.isPresent()) {
                return extractEnvironmentFromPayload(jobOutboxOpt.get().getPayload());
            }
        }
        return null;
    }

    private String extractEnvironmentFromPayload(String payloadJson) {
        if (!StringUtils.hasText(payloadJson)) {
            return null;
        }
        try {
            EInvoiceQueueMessage msg = objectMapper.readValue(payloadJson, EInvoiceQueueMessage.class);
            if (msg != null && StringUtils.hasText(msg.getEnvironment())) {
                return normalizeEnvironment(msg.getEnvironment());
            }
        } catch (Exception ignored) {
            // Legacy or malformed outbox payload without environment
        }
        return null;
    }

    private CompanyEInvoiceConfig resolveConfig(UUID companyId, UUID gstRegistrationId, String requestedEnvironment) {
        if (gstRegistrationId == null) {
            return null;
        }
        if (StringUtils.hasText(requestedEnvironment)) {
            String normalizedEnv = normalizeEnvironment(requestedEnvironment);
            return configRepository
                    .findByCompanyIdAndGstRegistrationIdAndEnvironmentAndIsActiveTrue(companyId, gstRegistrationId, normalizedEnv)
                    .orElseThrow(() -> new BadRequestException(
                            "No active E-Invoice configuration found for environment: " + normalizedEnv,
                            "MISSING_ENVIRONMENT_CONFIG"
                    ));
        }

        List<CompanyEInvoiceConfig> activeConfigs = configRepository
                .findAllByCompanyIdAndGstRegistrationIdAndIsActiveTrue(companyId, gstRegistrationId);
        if (activeConfigs == null || activeConfigs.isEmpty()) {
            return null;
        }
        if (activeConfigs.size() > 1) {
            throw new BadRequestException(
                    "Multiple active E-Invoice configurations found across environments. Specify environment explicitly.",
                    "AMBIGUOUS_ENVIRONMENT_CONFIG"
            );
        }
        return activeConfigs.get(0);
    }

    private EInvoiceProvider resolveProvider(EInvoiceProviderType type) {
        if (type == null) {
            type = EInvoiceProviderType.MOCK;
        }
        final EInvoiceProviderType target = type;
        return providers.stream()
                .filter(p -> p.getProviderType() == target)
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Unsupported or unregistered e-Invoice provider: " + target,
                        "UNKNOWN_PROVIDER"
                ));
    }

    private EInvoiceJobResponseDto mapJobToDto(EInvoiceJob job) {
        return EInvoiceJobResponseDto.builder()
                .jobId(job.getId())
                .invoiceId(job.getInvoiceId())
                .companyId(job.getCompanyId())
                .status(job.getStatus())
                .idempotencyKey(job.getIdempotencyKey())
                .irn(job.getIrn())
                .ackNumber(job.getAckNumber())
                .ackDate(job.getAckDate())
                .failureReason(job.getFailureReason())
                .isMock(job.getIsMock())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .build();
    }

    private CompanyEInvoiceConfigDto mapConfigToDto(CompanyEInvoiceConfig cfg) {
        return CompanyEInvoiceConfigDto.builder()
                .id(cfg.getId())
                .companyId(cfg.getCompanyId())
                .gstRegistrationId(cfg.getGstRegistrationId())
                .providerName(cfg.getProviderName())
                .environment(cfg.getEnvironment())
                .clientId(cfg.getClientId())
                .portalUsername(cfg.getPortalUsername())
                .hasClientSecret(StringUtils.hasText(cfg.getEncryptedClientSecret()))
                .hasPortalPassword(StringUtils.hasText(cfg.getEncryptedPortalPassword()))
                .autoGenerateOnApproval(cfg.getAutoGenerateOnApproval())
                .isActive(cfg.getIsActive())
                .tokenExpiresAt(cfg.getTokenExpiresAt())
                .build();
    }
}
