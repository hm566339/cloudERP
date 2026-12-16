package com.erp.account.modules.einvoice.service;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.einvoice.entity.IrpGstinAuthorization;
import com.erp.account.modules.einvoice.entity.IrpOnboardingAuditLog;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.repository.IrpOnboardingAuditLogRepository;
import com.erp.account.modules.gst.entity.GstRegistration;
import com.erp.account.modules.gst.repository.GstRegistrationRepository;
import com.erp.account.security.CurrentUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Records sanitized onboarding lifecycle audit events and enforces tenant/company/GSTIN ownership.
 * Never stores OTP, passwords, access tokens, or raw provider secrets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IrpOnboardingAuditService {

    private final IrpOnboardingAuditLogRepository auditLogRepository;
    private final CompanyRepository companyRepository;
    private final GstRegistrationRepository gstRegistrationRepository;

    public UUID validateTenantAndGstinOwnership(UUID companyId, UUID gstRegistrationId) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required", "MISSING_COMPANY_ID");
        }
        if (gstRegistrationId == null) {
            throw new BadRequestException("GST registration ID is mandatory", "MISSING_GST_REGISTRATION_ID");
        }

        UUID contextOrgId = CurrentUserContext.getOrganizationId();
        UUID organizationId = companyRepository.findById(companyId)
                .map(Company::getOrganizationId)
                .orElseThrow(() -> new BadRequestException("Company not found: " + companyId, "INVALID_COMPANY"));

        if (contextOrgId != null && !CurrentUserContext.isSystemAdmin() && !organizationId.equals(contextOrgId)) {
            throw new ForbiddenException("Access denied: company does not belong to the active organization");
        }

        GstRegistration reg = gstRegistrationRepository.findById(gstRegistrationId)
                .filter(r -> r.getCompanyId().equals(companyId) && !Boolean.TRUE.equals(r.getIsDeleted()))
                .orElseThrow(() -> new BadRequestException(
                        "GST registration not found or does not belong to company: " + gstRegistrationId,
                        "INVALID_GST_REGISTRATION"
                ));

        return organizationId;
    }

    @Transactional
    public IrpOnboardingAuditLog recordEvent(
            IrpGstinAuthorization authorization,
            String action,
            String previousStatus,
            String newStatus,
            String details,
            String errorCode) {
        String sanitized = PayloadSanitizer.sanitize(details);
        UUID actorId = CurrentUserContext.getUserId();
        String actorName = StringUtils.hasText(CurrentUserContext.getUserFullName())
                ? CurrentUserContext.getUserFullName()
                : CurrentUserContext.getUsername();

        IrpOnboardingAuditLog entry = IrpOnboardingAuditLog.builder()
                .organizationId(authorization.getOrganizationId())
                .companyId(authorization.getCompanyId())
                .gstRegistrationId(authorization.getGstRegistrationId())
                .authorizationId(authorization.getId())
                .provider(authorization.getProvider() != null ? authorization.getProvider() : EInvoiceProviderType.IRIS_IRP)
                .environment(authorization.getEnvironment())
                .action(action)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .actorId(actorId)
                .actorName(actorName)
                .sanitizedDetails(sanitized)
                .errorCode(errorCode)
                .build();

        return auditLogRepository.save(entry);
    }
}
