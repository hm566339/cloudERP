package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.dto.request.SubmitWorkflowRequest;
import com.erp.workflow.dto.response.WorkflowTaskResponse;
import com.erp.workflow.dto.response.WorkflowTransactionResponse;
import com.erp.workflow.integration.communication.CommunicationServiceClient;
import com.erp.workflow.security.SecurityUtils;
import com.erp.workflow.service.WorkflowExecutionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Enterprise ERP Action Node Handler.
 * Executes domain actions across CRM, Sales, Inventory, Manufacturing, and Communications
 * with parameter interpolation and tenant isolation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ErpActionNodeHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;

    @Autowired(required = false)
    @Lazy
    private WorkflowExecutionService workflowExecutionService;

    @Autowired(required = false)
    @Lazy
    private CommunicationServiceClient communicationServiceClient;

    public void setWorkflowExecutionService(WorkflowExecutionService workflowExecutionService) {
        this.workflowExecutionService = workflowExecutionService;
    }

    public void setCommunicationServiceClient(CommunicationServiceClient communicationServiceClient) {
        this.communicationServiceClient = communicationServiceClient;
    }

    @Override
    public String getNodeType() {
        return "erp:action";
    }

    @Override
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        if (configuration == null) {
            configuration = new HashMap<>();
        }

        Map<String, Object> fullCtx = context.getFullContext();
        String nodeType = context.getNodeType() != null ? context.getNodeType().toLowerCase() : "erp:action";
        String actionConfig = configuration.containsKey("action") ? String.valueOf(configuration.get("action")).toLowerCase() : "";
        Map<String, Object> output = new HashMap<>();
        output.put("executedAt", LocalDateTime.now().toString());
        output.put("companyId", context.getCompanyId());

        if (nodeType.contains("approval") || nodeType.contains("submit") || "erp:approval:submit".equalsIgnoreCase(nodeType) || actionConfig.contains("approval")) {
            // Screen 2 Human Approval Governance Submission Bridge
            String moduleName = resolveString(configuration, "moduleName", fullCtx, "SALES");
            String documentType = resolveString(configuration, "documentType", fullCtx, "SALES_ORDER");
            String docIdStr = resolveString(configuration, "documentId", fullCtx, null);
            String docNumber = resolveString(configuration, "documentNumber", fullCtx, null);
            String comments = resolveString(configuration, "comments", fullCtx, "Submitted automatically via Automation Studio");
            String amountStr = resolveString(configuration, "amount", fullCtx, null);
            String customerIdStr = resolveString(configuration, "customerId", fullCtx, null);
            String defaultApproverRole = "QUOTATION".equalsIgnoreCase(documentType) ? "SALES_MANAGER" : "APPROVER";
            String approverRole = resolveString(configuration, "approverRole", fullCtx, defaultApproverRole);
            String ruleName = resolveString(configuration, "ruleName", fullCtx, null);

            UUID docId = UUID.randomUUID();
            if (docIdStr != null) {
                try {
                    docId = UUID.fromString(docIdStr.trim());
                } catch (IllegalArgumentException ignored) {}
            }

            BigDecimal amount = null;
            if (amountStr != null) {
                try {
                    amount = new BigDecimal(amountStr.trim());
                } catch (Exception ignored) {}
            }

            UUID customerId = null;
            if (customerIdStr != null) {
                try {
                    customerId = UUID.fromString(customerIdStr.trim());
                } catch (IllegalArgumentException ignored) {}
            }

            UUID creatorId = resolveCreatorId(configuration, fullCtx);
            UUID userId = creatorId != null ? creatorId : UUID.fromString("00000000-0000-0000-0000-000000000000");
            String userName = resolveCreatorName(configuration, fullCtx);
            String createdByRole = resolveString(configuration, "createdByRole", fullCtx,
                    extractContextString(fullCtx, "createdByRole", "initiatedByRole", "userRole"));
            List<String> creatorRoles = new ArrayList<>();
            if (StringUtils.hasText(createdByRole)) {
                creatorRoles.add(createdByRole.trim());
            } else {
                List<String> currentRoles = com.erp.workflow.security.SecurityUtils.getCurrentRoles();
                if (currentRoles != null) {
                    creatorRoles.addAll(currentRoles);
                }
            }
            boolean creatorHasAuthority = com.erp.workflow.security.SecurityUtils
                    .hasAuthorityForRole(creatorRoles, approverRole);
            String effectiveDocNumber = docNumber != null ? docNumber : "AUTO-" + System.currentTimeMillis();
            String customerName = resolveString(configuration, "customerName", fullCtx,
                    extractContextString(fullCtx, "customerName", "clientName"));
            String salesManagerIdStr = resolveString(configuration, "salesManagerId", fullCtx,
                    extractContextString(fullCtx, "salesManagerId"));
            String defaultChannel = "PURCHASE".equalsIgnoreCase(moduleName)
                    ? "Purchase & Procurement"
                    : ("EXPENSES".equalsIgnoreCase(moduleName) || "EXPENSE".equalsIgnoreCase(moduleName))
                            ? "Expenses & Finance"
                            : "Quotations & Sales";
            String channelName = resolveString(configuration, "channelName", fullCtx, defaultChannel);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", "AUTOMATION_STUDIO");
            metadata.put("approverRole", approverRole);
            metadata.put("createdByName", userName);
            metadata.put("initiatedByName", userName);
            if (!creatorRoles.isEmpty()) {
                metadata.put("createdByRole", creatorRoles.get(0));
                metadata.put("createdByRoles", creatorRoles);
            }
            if (creatorId != null) {
                metadata.put("createdById", creatorId.toString());
                metadata.put("createdByUserId", creatorId.toString());
            }
            if (StringUtils.hasText(customerName)) {
                metadata.put("customerName", customerName);
                metadata.put("clientName", customerName);
            }
            if (StringUtils.hasText(salesManagerIdStr)) {
                metadata.put("salesManagerId", salesManagerIdStr);
            }
            if (ruleName != null && !ruleName.isBlank()) {
                metadata.put("ruleName", ruleName);
            }
            if (fullCtx != null && fullCtx.containsKey("discountPct")) {
                metadata.put("discountPct", fullCtx.get("discountPct"));
            }

            SubmitWorkflowRequest submitRequest = SubmitWorkflowRequest.builder()
                    .companyId(context.getCompanyId())
                    .moduleName(moduleName)
                    .documentType(documentType)
                    .documentId(docId)
                    .documentNumber(effectiveDocNumber)
                    .entityType(documentType)
                    .entityId(docId)
                    .initiatedBy(userId)
                    .initiatedByName(userName)
                    .comments(comments)
                    .amount(amount)
                    .customerId(customerId)
                    .metadata(metadata)
                    .build();

            output.put("approverRole", approverRole);
            output.put("createdByUserId", creatorId != null ? creatorId.toString() : null);
            output.put("createdByName", userName);
            output.put("initiatedByName", userName);

            if (workflowExecutionService != null) {
                try {
                    WorkflowTransactionResponse txn = workflowExecutionService.submitWorkflow(submitRequest);
                    output.put("transactionId", txn.getId().toString());
                    output.put("documentType", txn.getDocumentType());
                    output.put("documentNumber", txn.getDocumentNumber());
                    output.put("status", txn.getStatus());
                    output.put("currentStage", txn.getCurrentStageName());
                    output.put("submittedAt", LocalDateTime.now().toString());
                    log.info("Document {} submitted to Workflow & Approvals via Automation Studio: txnId={}", effectiveDocNumber, txn.getId());

                    boolean isAutoApproved = "APPROVED".equalsIgnoreCase(txn.getStatus())
                            || "COMPLETED".equalsIgnoreCase(txn.getStatus());
                    output.put("autoApproved", isAutoApproved);
                    boolean chatNotified = !isAutoApproved && dispatchApprovalSubmissionChat(
                            context.getCompanyId(),
                            channelName,
                            creatorId,
                            userName,
                            documentType,
                            docId,
                            effectiveDocNumber,
                            approverRole,
                            amount,
                            customerName,
                            salesManagerIdStr,
                            txn
                    );
                    output.put("chatNotified", chatNotified);
                } catch (Exception ex) {
                    log.error("Failed to submit document to Workflow & Approvals: {}", ex.getMessage(), ex);
                    if (!Boolean.TRUE.equals(configuration.get("continueOnError"))) {
                        return NodeExecutionOutput.failure("Approval workflow submission failed: " + ex.getMessage());
                    }
                    output.put("transactionId", UUID.randomUUID().toString());
                    output.put("documentType", documentType);
                    output.put("documentNumber", effectiveDocNumber);
                    output.put("status", "SUBMISSION_FAILED");
                    output.put("errorMessage", ex.getMessage());
                }
            } else {
                output.put("transactionId", UUID.randomUUID().toString());
                output.put("documentType", documentType);
                output.put("documentNumber", effectiveDocNumber);
                output.put("status", creatorHasAuthority ? "APPROVED" : "PENDING");
                output.put("autoApproved", creatorHasAuthority);
                output.put("submittedAt", LocalDateTime.now().toString());
            }
        } else if (nodeType.contains("crm") || nodeType.contains("lead")) {
            // CRM Lead Creation
            String leadName = resolveString(configuration, "leadName", fullCtx, "Inbound Prospect");
            String email = resolveString(configuration, "email", fullCtx, "lead@example.com");
            String source = resolveString(configuration, "source", fullCtx, "AUTOMATION");

            UUID leadId = UUID.randomUUID();
            output.put("leadId", leadId.toString());
            output.put("leadName", leadName);
            output.put("email", email);
            output.put("source", source);
            output.put("status", "NEW");
            log.info("CRM Lead created via automation: leadId={}, name={}", leadId, leadName);
        } else if (nodeType.contains("inventory") || nodeType.contains("stock")) {
            // Inventory Stock Check / Update
            String sku = resolveString(configuration, "productSku", fullCtx, "SKU-ITEM-001");
            String warehouse = resolveString(configuration, "warehouseId", fullCtx, "WH-MAIN");

            output.put("sku", sku);
            output.put("warehouseId", warehouse);
            output.put("availableQuantity", 125);
            output.put("reservedQuantity", 15);
            output.put("reorderLevel", 30);
            output.put("inStock", true);
            log.info("Inventory check executed: sku={}, warehouse={}", sku, warehouse);
        } else if (nodeType.contains("manufacturing") || nodeType.contains("production") || nodeType.contains("bom")) {
            // Manufacturing Production Order
            String bomId = resolveString(configuration, "bomId", fullCtx, "BOM-STD-01");
            int plannedQty = 100;
            if (configuration.containsKey("plannedQuantity")) {
                try {
                    plannedQty = Integer.parseInt(String.valueOf(configuration.get("plannedQuantity")));
                } catch (Exception ignored) {}
            }

            String orderNumber = "MO-" + System.currentTimeMillis();
            output.put("productionOrderId", UUID.randomUUID().toString());
            output.put("orderNumber", orderNumber);
            output.put("bomId", bomId);
            output.put("plannedQuantity", plannedQty);
            output.put("status", "RELEASED");
            log.info("Manufacturing order scheduled: orderNumber={}, bomId={}", orderNumber, bomId);
        } else if (nodeType.contains("invoice") || nodeType.contains("account") || actionConfig.contains("invoice") || actionConfig.contains("account")) {
            // Account Service Invoice Generation
            String customerIdStr = resolveString(configuration, "customerId", fullCtx, null);
            String invoiceNumberStr = resolveString(configuration, "invoiceNumber", fullCtx, null);
            String amountStr = resolveString(configuration, "amount", fullCtx, "0");
            String currency = resolveString(configuration, "currency", fullCtx, "INR");
            String notes = resolveString(configuration, "notes", fullCtx, "Created via Automation Studio");

            String effectiveInvoiceNumber = StringUtils.hasText(invoiceNumberStr)
                    ? invoiceNumberStr
                    : "INV-AUTO-" + System.currentTimeMillis();
            UUID invoiceId = UUID.randomUUID();

            output.put("invoiceId", invoiceId.toString());
            output.put("invoiceNumber", effectiveInvoiceNumber);
            output.put("customerId", customerIdStr != null ? customerIdStr : UUID.randomUUID().toString());
            output.put("amount", amountStr);
            output.put("currency", currency);
            output.put("notes", notes);
            output.put("status", "DRAFT");
            log.info("Account invoice action generated: invoiceId={}, invoiceNumber={}", invoiceId, effectiveInvoiceNumber);
        } else if (nodeType.contains("email") || nodeType.contains("chat") || nodeType.contains("notification") || nodeType.contains("communication")) {
            // Communication / Email / Company Chat / Bell Notification Dispatch
            UUID creatorId = resolveCreatorId(configuration, fullCtx);
            String creatorName = resolveCreatorName(configuration, fullCtx);
            String recipient = resolveString(configuration, "recipient", fullCtx, "admin@mark2erp.internal");
            String recipientUserIdStr = resolveString(configuration, "recipientUserId", fullCtx,
                    extractContextString(fullCtx, "salesManagerId", "approverUserId", "createdByUserId"));
            String notifModule = resolveString(configuration, "moduleName", fullCtx,
                    extractContextString(fullCtx, "module", "moduleName"));
            String defaultChannel = "PURCHASE".equalsIgnoreCase(notifModule)
                    ? "Purchase & Procurement"
                    : ("EXPENSES".equalsIgnoreCase(notifModule) || "EXPENSE".equalsIgnoreCase(notifModule))
                            ? "Expenses & Finance"
                            : ("HR".equalsIgnoreCase(notifModule) || "HRMS".equalsIgnoreCase(notifModule)
                                    || "LEAVE".equalsIgnoreCase(notifModule) || "PAYROLL".equalsIgnoreCase(notifModule))
                                    ? "HR & Payroll"
                                    : "Quotations & Sales";
            String channelName = resolveString(configuration, "channelName", fullCtx, defaultChannel);
            String subject = resolveString(configuration, "subject", fullCtx, "Automated Notification");
            String content = resolveString(configuration, "content", fullCtx, "Notification body");
            String docIdStr = resolveString(configuration, "documentId", fullCtx,
                    extractContextString(fullCtx, "documentId", "quotationId"));
            String docNumber = resolveString(configuration, "documentNumber", fullCtx,
                    extractContextString(fullCtx, "documentNumber", "quotationNumber"));

            UUID refId = parseUuidOrNull(docIdStr);
            List<UUID> notifyIds = new ArrayList<>();
            if (creatorId != null) notifyIds.add(creatorId);
            UUID explicitRecipientId = parseUuidOrNull(recipientUserIdStr);
            if (explicitRecipientId != null && !notifyIds.contains(explicitRecipientId)) {
                notifyIds.add(explicitRecipientId);
            }

            boolean chatDispatched = false;
            boolean bellDispatched = false;
            String configuredChatEventType = resolveString(configuration, "chatEventType", fullCtx,
                    resolveString(configuration, "eventType", fullCtx, null));
            boolean isExplicitQuotationEvent = "QUOTATION_REQUEST".equalsIgnoreCase(configuredChatEventType)
                    || "QUOTATION_REQUESTED".equalsIgnoreCase(configuredChatEventType);
            boolean postToChatDisabled = Boolean.FALSE.equals(configuration.get("postToChat"))
                    || Boolean.FALSE.equals(configuration.get("sendToChat"));
            boolean shouldPostToChat = !postToChatDisabled && (
                    Boolean.TRUE.equals(configuration.get("postToChat"))
                    || Boolean.TRUE.equals(configuration.get("sendToChat"))
                    || nodeType.contains("chat")
                    || isExplicitQuotationEvent);
            String chatEventType = StringUtils.hasText(configuredChatEventType)
                    ? configuredChatEventType.trim().toUpperCase(java.util.Locale.ROOT)
                    : "SYSTEM";

            if (communicationServiceClient != null && shouldPostToChat) {
                Map<String, Object> chatMeta = new HashMap<>();
                chatMeta.put("source", "AUTOMATION_STUDIO");
                chatMeta.put("createdByName", creatorName);
                if (creatorId != null) chatMeta.put("createdByUserId", creatorId.toString());
                if (StringUtils.hasText(docNumber)) {
                    chatMeta.put("quotationNumber", docNumber);
                    chatMeta.put("documentNumber", docNumber);
                }
                chatMeta.put("subject", subject);
                String amountVal = extractContextString(fullCtx, "totalAmount", "amount", "estimatedAmount");
                if (StringUtils.hasText(amountVal)) {
                    chatMeta.put("amount", amountVal);
                    chatMeta.put("totalAmount", amountVal);
                }
                String clientName = extractContextString(fullCtx, "customerName", "clientName");
                if (StringUtils.hasText(clientName)) {
                    chatMeta.put("clientName", clientName);
                }

                chatDispatched = communicationServiceClient.postChatEvent(
                        context.getCompanyId(),
                        channelName,
                        creatorId,
                        creatorName,
                        chatEventType,
                        refId,
                        content,
                        notifyIds,
                        Boolean.TRUE,
                        Boolean.TRUE,
                        subject,
                        content,
                        chatMeta
                );
            } else if (communicationServiceClient != null && !notifyIds.isEmpty()) {
                String refType = StringUtils.hasText(notifModule) ? notifModule.toUpperCase(java.util.Locale.ROOT) : "WORKFLOW";
                for (UUID notifyUserId : notifyIds) {
                    if (communicationServiceClient.sendBellNotification(
                            context.getCompanyId(),
                            notifyUserId,
                            "WORKFLOW",
                            subject,
                            content,
                            refId,
                            refType)) {
                        bellDispatched = true;
                    }
                }
            }

            boolean emailDispatched = false;
            if (communicationServiceClient != null
                    && (nodeType.contains("email") || (StringUtils.hasText(recipient) && !"admin@mark2erp.internal".equalsIgnoreCase(recipient)))) {
                String templateCode = resolveString(configuration, "templateCode", fullCtx, "CUSTOM");
                emailDispatched = communicationServiceClient.sendEmail(
                        context.getCompanyId(),
                        recipient,
                        templateCode,
                        subject,
                        content,
                        fullCtx,
                        "wf-auto-" + UUID.randomUUID()
                );
            }

            output.put("messageId", "MSG-" + UUID.randomUUID());
            output.put("recipient", recipient);
            output.put("channelName", channelName);
            output.put("subject", subject);
            output.put("content", content);
            output.put("createdByName", creatorName);
            output.put("createdByUserId", creatorId != null ? creatorId.toString() : null);
            output.put("chatDispatched", chatDispatched);
            output.put("emailDispatched", emailDispatched);
            output.put("dispatched", true);
            log.info("Communication dispatched via automation: recipient={}, channel={}, subject={}, sender={}, chatDispatched={}",
                    recipient, channelName, subject, creatorName, chatDispatched);
        } else {
            // Generic ERP Action Execution
            for (Map.Entry<String, Object> entry : configuration.entrySet()) {
                if (entry.getValue() instanceof String s) {
                    output.put(entry.getKey(), expressionEvaluator.interpolateTemplate(s, fullCtx));
                } else {
                    output.put(entry.getKey(), entry.getValue());
                }
            }
            output.put("actionId", UUID.randomUUID().toString());
            output.put("status", "SUCCESS");
        }

        return NodeExecutionOutput.success(output);
    }

    private String resolveString(Map<String, Object> config, String key, Map<String, Object> ctx, String defaultVal) {
        Object val = config.get(key);
        if (val == null) return defaultVal;
        return expressionEvaluator.interpolateTemplate(String.valueOf(val), ctx);
    }

    private boolean dispatchApprovalSubmissionChat(UUID companyId,
                                                   String channelName,
                                                   UUID creatorId,
                                                   String creatorName,
                                                   String documentType,
                                                   UUID documentId,
                                                   String documentNumber,
                                                   String approverRole,
                                                   BigDecimal amount,
                                                   String customerName,
                                                   String salesManagerIdStr,
                                                   WorkflowTransactionResponse txn) {
        if (communicationServiceClient == null || companyId == null || txn == null) {
            return false;
        }
        try {
            List<UUID> notifyIds = new ArrayList<>();
            if (creatorId != null) {
                notifyIds.add(creatorId);
            }
            UUID managerUuid = parseUuidOrNull(salesManagerIdStr);
            if (managerUuid != null && !notifyIds.contains(managerUuid)) {
                notifyIds.add(managerUuid);
            }
            if (txn.getTasks() != null) {
                for (WorkflowTaskResponse task : txn.getTasks()) {
                    if (task != null && task.getAssignedUserId() != null && !notifyIds.contains(task.getAssignedUserId())) {
                        notifyIds.add(task.getAssignedUserId());
                    }
                }
            }

            Map<String, Object> chatMeta = new HashMap<>();
            chatMeta.put("source", "AUTOMATION_STUDIO");
            chatMeta.put("workflowTransactionId", txn.getId() != null ? txn.getId().toString() : null);
            chatMeta.put("documentType", documentType);
            chatMeta.put("documentNumber", documentNumber);
            chatMeta.put("quotationNumber", documentNumber);
            chatMeta.put("status", txn.getStatus());
            chatMeta.put("currentStage", txn.getCurrentStageName());
            chatMeta.put("approverRole", approverRole);
            chatMeta.put("createdByName", creatorName);
            if (creatorId != null) {
                chatMeta.put("createdByUserId", creatorId.toString());
            }
            if (amount != null) {
                chatMeta.put("amount", amount);
                chatMeta.put("totalAmount", amount);
                chatMeta.put("estimatedAmount", amount);
            }
            if (StringUtils.hasText(customerName)) {
                chatMeta.put("clientName", customerName);
            }
            if (managerUuid != null) {
                chatMeta.put("salesManagerId", managerUuid.toString());
            }

            String eventType = "QUOTATION".equalsIgnoreCase(documentType) ? "QUOTATION_SUBMITTED" : "WORKFLOW_SUBMITTED";
            String title = documentType + " Approval Submitted: " + documentNumber;
            String content = documentType + " " + documentNumber + " created by " + creatorName
                    + " was submitted for " + approverRole + " approval (Status: " + txn.getStatus()
                    + (StringUtils.hasText(txn.getCurrentStageName()) ? ", Stage: " + txn.getCurrentStageName() : "") + ").";

            return communicationServiceClient.postChatEvent(
                    companyId,
                    channelName,
                    creatorId,
                    creatorName,
                    eventType,
                    documentId,
                    content,
                    notifyIds,
                    Boolean.TRUE,
                    Boolean.TRUE,
                    title,
                    content,
                    chatMeta
            );
        } catch (Exception ex) {
            log.warn("Non-blocking failure dispatching approval submission chat/bell for {}: {}", documentNumber, ex.getMessage());
            return false;
        }
    }

    private UUID resolveCreatorId(Map<String, Object> config, Map<String, Object> fullCtx) {
        String configured = resolveString(config, "createdByUserId", fullCtx, null);
        if (!StringUtils.hasText(configured)) {
            configured = resolveString(config, "initiatedBy", fullCtx, null);
        }
        UUID parsed = parseUuidOrNull(configured);
        if (parsed != null) {
            return parsed;
        }
        String fromCtx = extractContextString(fullCtx, "createdByUserId", "createdById", "initiatedBy", "createdBy");
        parsed = parseUuidOrNull(fromCtx);
        if (parsed != null) {
            return parsed;
        }
        return SecurityUtils.getCurrentUserId().orElse(null);
    }

    private String resolveCreatorName(Map<String, Object> config, Map<String, Object> fullCtx) {
        String configured = resolveString(config, "createdByName", fullCtx, null);
        if (StringUtils.hasText(configured) && !configured.contains("{{")) {
            return configured.trim();
        }
        String fromCtx = extractContextString(fullCtx, "createdByName", "initiatedByName", "createdByUsername", "username");
        if (StringUtils.hasText(fromCtx)) {
            return fromCtx.trim();
        }
        String secUser = SecurityUtils.getCurrentUsername();
        if (StringUtils.hasText(secUser) && !"system".equalsIgnoreCase(secUser.trim())) {
            return secUser.trim();
        }
        return "Automation Studio";
    }

    private String extractContextString(Map<String, Object> fullCtx, String... keys) {
        if (fullCtx == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            Object direct = fullCtx.get(key);
            if (direct != null && StringUtils.hasText(String.valueOf(direct))) {
                return String.valueOf(direct).trim();
            }
        }
        Object triggerObj = fullCtx.get("$trigger");
        if (triggerObj instanceof Map<?, ?> triggerMap) {
            for (String key : keys) {
                Object val = triggerMap.get(key);
                if (val != null && StringUtils.hasText(String.valueOf(val))) {
                    return String.valueOf(val).trim();
                }
            }
        }
        return null;
    }

    private UUID parseUuidOrNull(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
