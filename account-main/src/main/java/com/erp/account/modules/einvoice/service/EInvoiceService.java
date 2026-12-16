package com.erp.account.modules.einvoice.service;

import com.erp.account.modules.einvoice.dto.*;

import java.util.UUID;

public interface EInvoiceService {

    /**
     * Enqueues an asynchronous e-Invoice generation job via RabbitMQ.
     */
    EInvoiceJobResponseDto requestGeneration(UUID invoiceId, EInvoiceGenerateRequestDto request, UUID companyId);

    /**
     * Retrieves current e-Invoice status and IRN details for a sales invoice.
     */
    EInvoiceStatusResponseDto getInvoiceStatus(UUID invoiceId, UUID companyId);

    /**
     * Retrieves status of a specific background job.
     */
    EInvoiceJobResponseDto getJob(UUID jobId, UUID companyId);

    /**
     * Cancels an existing e-Invoice and IRN.
     */
    default EInvoiceStatusResponseDto cancelEInvoice(UUID invoiceId, EInvoiceCancelRequestDto request, UUID companyId) {
        return cancelEInvoice(invoiceId, request, companyId, request != null ? request.getEnvironment() : null);
    }

    /**
     * Cancels an existing e-Invoice and IRN within an explicit environment.
     */
    EInvoiceStatusResponseDto cancelEInvoice(UUID invoiceId, EInvoiceCancelRequestDto request, UUID companyId, String environment);

    /**
     * Queries provider and reconciles an uncertain/timeout e-Invoice status.
     */
    default EInvoiceStatusResponseDto reconcileStatus(UUID invoiceId, UUID companyId) {
        return reconcileStatus(invoiceId, companyId, null);
    }

    /**
     * Queries provider and reconciles an uncertain/timeout e-Invoice status within an explicit environment.
     */
    EInvoiceStatusResponseDto reconcileStatus(UUID invoiceId, UUID companyId, String environment);

    /**
     * Retrieves company/GSTIN provider configuration.
     */
    default CompanyEInvoiceConfigDto getConfig(UUID companyId, UUID gstRegistrationId) {
        return getConfig(companyId, gstRegistrationId, "SANDBOX");
    }

    /**
     * Retrieves company/GSTIN provider configuration for a specific environment (SANDBOX or PRODUCTION).
     */
    CompanyEInvoiceConfigDto getConfig(UUID companyId, UUID gstRegistrationId, String environment);

    /**
     * Saves company/GSTIN provider configuration.
     */
    CompanyEInvoiceConfigDto saveConfig(CompanyEInvoiceConfigDto dto, UUID companyId);

    /**
     * Retrieves organization-level E-Invoice enable/disable setting (default OFF/false).
     */
    OrganizationEInvoiceSettingDto getOrganizationSetting(UUID companyId);

    /**
     * Updates organization-level E-Invoice enable/disable setting with audit & concurrency safety.
     */
    OrganizationEInvoiceSettingDto updateOrganizationSetting(UUID companyId, boolean enabled, String reason);

    /**
     * Returns true if E-Invoice is enabled at the organization level for the given company.
     */
    boolean isOrganizationEInvoiceEnabled(UUID companyId);
}
