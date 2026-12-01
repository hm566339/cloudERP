package com.erp.account.integration.workflow.client;

import com.erp.account.modules.customer.entity.Customer;
import com.erp.account.security.CurrentUserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shared non-blocking helper to publish standardized Sales and Accounts domain events
 * to Automation Studio via {@link WorkflowClient}.
 */
@Slf4j
public final class SalesDomainEventHelper {

    private SalesDomainEventHelper() {
    }

    public static void publishDocumentEvent(
            WorkflowClient workflowClient,
            UUID companyId,
            String eventName,
            String documentType,
            UUID documentId,
            String documentNumber,
            Customer customer,
            UUID fallbackCustomerId,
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
            payload.put("documentId", documentId.toString());
            payload.put("documentNumber", documentNumber);

            UUID resolvedCustomerId = (customer != null && customer.getId() != null) ? customer.getId() : fallbackCustomerId;
            payload.put("customerId", resolvedCustomerId != null ? resolvedCustomerId.toString() : null);
            payload.put("customerName", customer != null ? customer.getCustomerName() : null);
            payload.put("customerEmail", customer != null ? customer.getEmail() : null);

            payload.put("amount", amount);
            payload.put("totalAmount", amount);
            payload.put("currency", currency != null ? currency : "INR");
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

            log.info("Publishing '{}' domain event for {} {} to Automation Studio", eventName, documentType, documentNumber);
            workflowClient.publishDomainEvent(companyId, eventName, documentType, documentId, documentNumber, payload);
        } catch (Exception e) {
            log.warn("Failed to publish {} domain event for {} {}: {}", eventName, documentType, documentNumber, e.getMessage());
        }
    }
}
