package com.erp.manufacturing.workflow.client;

import com.erp.manufacturing.util.CurrentUserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shared non-blocking helper to publish standardized Manufacturing domain events
 * to Automation Studio via {@link WorkflowClient} after transaction commit.
 */
@Slf4j
public final class ManufacturingDomainEventHelper {

    private ManufacturingDomainEventHelper() {
    }

    public static void publishDocumentEvent(
            WorkflowClient workflowClient,
            UUID companyId,
            String eventName,
            String documentType,
            UUID documentId,
            String documentNumber,
            UUID productId,
            String productName,
            String bomCode,
            String workCenterName,
            BigDecimal quantity,
            BigDecimal amount,
            String status,
            Map<String, Object> extraFields) {
        if (workflowClient == null || companyId == null || !StringUtils.hasText(eventName) || documentId == null) {
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("documentId", documentId.toString());
            payload.put("documentNumber", documentNumber);
            payload.put("productId", productId != null ? productId.toString() : null);
            payload.put("productName", productName);
            payload.put("bomCode", bomCode);
            payload.put("workCenterName", workCenterName);
            payload.put("quantity", quantity);
            payload.put("amount", amount);
            payload.put("totalAmount", amount);
            payload.put("status", status);

            UUID currentUserId = CurrentUserContext.getUserId();
            String currentUsername = CurrentUserContext.getUsername();
            String currentFullName = CurrentUserContext.getUserFullName();
            String effectiveName = StringUtils.hasText(currentFullName) ? currentFullName : currentUsername;

            if (currentUserId != null) {
                payload.put("createdBy", currentUserId.toString());
                payload.put("createdById", currentUserId.toString());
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

            Runnable dispatchTask = () -> {
                try {
                    log.info("Publishing '{}' domain event for {} {} to Automation Studio", eventName, documentType, documentNumber);
                    workflowClient.publishDomainEvent(companyId, eventName, documentType, documentId, documentNumber, payload);
                } catch (Exception ex) {
                    log.warn("Failed to publish {} domain event for {} {}: {}", eventName, documentType, documentNumber, ex.getMessage());
                }
            };

            if (TransactionSynchronizationManager.isSynchronizationActive()
                    && TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        dispatchTask.run();
                    }
                });
            } else {
                dispatchTask.run();
            }
        } catch (Exception e) {
            log.warn("Failed preparing {} domain event for {} {}: {}", eventName, documentType, documentNumber, e.getMessage());
        }
    }
}
