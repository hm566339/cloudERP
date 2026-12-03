package com.erp.account.integration.workflow.client;

import com.erp.account.modules.vendor.entity.Vendor;
import com.erp.account.security.CurrentUserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shared non-blocking helper to publish standardized Purchase and Expense domain events
 * to Automation Studio via {@link WorkflowClient}, keeping payload fields normalized
 * ($trigger.amount, $trigger.documentNumber, $trigger.status, etc.) across all modules.
 */
@Slf4j
public final class ErpDomainEventHelper {

    private ErpDomainEventHelper() {
    }

    public static void publishPurchaseEvent(
            WorkflowClient workflowClient,
            UUID companyId,
            String eventName,
            String documentType,
            UUID documentId,
            String documentNumber,
            Vendor vendor,
            UUID fallbackVendorId,
            BigDecimal amount,
            String currency,
            LocalDate documentDate,
            String status,
            Map<String, Object> extraFields) {
        if (workflowClient == null || companyId == null || eventName == null || documentId == null) {
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("module", "PURCHASE");
            payload.put("documentId", documentId.toString());
            payload.put("documentNumber", documentNumber);

            UUID resolvedVendorId = (vendor != null && vendor.getId() != null) ? vendor.getId() : fallbackVendorId;
            payload.put("vendorId", resolvedVendorId != null ? resolvedVendorId.toString() : null);
            payload.put("vendorName", vendor != null ? vendor.getVendorName() : null);
            payload.put("vendorEmail", vendor != null ? vendor.getEmail() : null);

            populateCommonFields(payload, amount, currency, documentDate, status, extraFields);

            log.info("Publishing Purchase domain event '{}' for {} {} (companyId={})",
                    eventName, documentType, documentNumber, companyId);
            workflowClient.publishDomainEvent(companyId, eventName, documentType, documentId, documentNumber, payload);
        } catch (Exception e) {
            log.warn("Failed to publish {} domain event for {} {}: {}", eventName, documentType, documentNumber, e.getMessage());
        }
    }

    public static void publishExpenseEvent(
            WorkflowClient workflowClient,
            UUID companyId,
            String eventName,
            String documentType,
            UUID documentId,
            String documentNumber,
            UUID requesterId,
            BigDecimal amount,
            String currency,
            LocalDate documentDate,
            String status,
            Map<String, Object> extraFields) {
        if (workflowClient == null || companyId == null || eventName == null || documentId == null) {
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("module", "EXPENSES");
            payload.put("documentId", documentId.toString());
            payload.put("documentNumber", documentNumber);
            if (requesterId != null) {
                payload.put("requesterId", requesterId.toString());
            }

            populateCommonFields(payload, amount, currency, documentDate, status, extraFields);

            log.info("Publishing Expense domain event '{}' for {} {} (companyId={})",
                    eventName, documentType, documentNumber, companyId);
            workflowClient.publishDomainEvent(companyId, eventName, documentType, documentId, documentNumber, payload);
        } catch (Exception e) {
            log.warn("Failed to publish {} domain event for {} {}: {}", eventName, documentType, documentNumber, e.getMessage());
        }
    }

    public static void publishAccountingEvent(
            WorkflowClient workflowClient,
            UUID companyId,
            String eventName,
            String documentType,
            UUID documentId,
            String documentNumber,
            BigDecimal amount,
            String currency,
            LocalDate documentDate,
            String status,
            Map<String, Object> extraFields) {
        if (workflowClient == null || companyId == null || eventName == null || documentId == null) {
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("module", "ACCOUNT");
            payload.put("documentId", documentId.toString());
            payload.put("documentNumber", documentNumber);

            populateCommonFields(payload, amount, currency, documentDate, status, extraFields);

            log.info("Publishing Accounting domain event '{}' for {} {} (companyId={})",
                    eventName, documentType, documentNumber, companyId);
            workflowClient.publishDomainEvent(companyId, eventName, documentType, documentId, documentNumber, payload);
        } catch (Exception e) {
            log.warn("Failed to publish {} domain event for {} {}: {}", eventName, documentType, documentNumber, e.getMessage());
        }
    }

    private static void populateCommonFields(
            Map<String, Object> payload,
            BigDecimal amount,
            String currency,
            LocalDate documentDate,
            String status,
            Map<String, Object> extraFields) {
        payload.put("amount", amount != null ? amount : BigDecimal.ZERO);
        payload.put("totalAmount", amount != null ? amount : BigDecimal.ZERO);
        payload.put("currency", StringUtils.hasText(currency) ? currency : "INR");
        payload.put("documentDate", documentDate != null ? documentDate.toString() : null);
        payload.put("status", status);

        UUID currentUserId = CurrentUserContext.getUserId();
        String currentUsername = CurrentUserContext.getUsername();
        String currentFullName = CurrentUserContext.getUserFullName();
        String effectiveName = StringUtils.hasText(currentFullName) ? currentFullName : currentUsername;

        if (currentUserId != null) {
            payload.put("createdBy", currentUserId.toString());
            payload.put("createdById", currentUserId.toString());
            payload.put("createdByUserId", currentUserId.toString());
            payload.put("initiatedBy", currentUserId.toString());
        }
        if (StringUtils.hasText(effectiveName)) {
            payload.put("createdByName", effectiveName);
            payload.put("initiatedByName", effectiveName);
        }
        if (StringUtils.hasText(currentUsername)) {
            payload.put("createdByUsername", currentUsername);
        }
        if (StringUtils.hasText(CurrentUserContext.getUserRole())) {
            payload.put("createdByRole", CurrentUserContext.getUserRole());
        }

        if (extraFields != null && !extraFields.isEmpty()) {
            extraFields.forEach((k, v) -> {
                if (v != null) {
                    payload.put(k, v);
                }
            });
        }
    }
}
