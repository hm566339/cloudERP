package com.erp.account.integration.workflow.client;

import com.erp.account.common.dto.request.ApiRequest;
import com.erp.account.common.dto.response.ApiResponse;
import com.erp.account.common.exception.BadRequestException;
import com.erp.account.integration.workflow.dto.WorkflowActionRequestDto;
import com.erp.account.integration.workflow.dto.WorkflowSubmitRequestDto;
import com.erp.account.integration.workflow.dto.WorkflowTaskDto;
import com.erp.account.integration.workflow.dto.WorkflowTransactionDto;
import com.erp.account.security.CurrentUserContext;
import com.erp.account.util.TenantUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowClientImpl implements WorkflowClient {

    private final WorkflowServiceClient feignClient;

    @Value("${account.service.callback-base-url:http://account-service:8081}")
    private String callbackBaseUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    public void setInternalServiceToken(String internalServiceToken) {
        this.internalServiceToken = internalServiceToken;
    }

    private String resolveModuleName(String documentType) {
        if (documentType == null)
            return "ACCOUNT";
        switch (documentType.toUpperCase()) {
            case "QUOTATION":
            case "PROFORMA_INVOICE":
            case "SALES_ORDER":
            case "DELIVERY_CHALLAN":
            case "SALES_INVOICE":
            case "SALES":
            case "RECEIPT_VOUCHER":
                return "SALES";
            case "PURCHASE_ORDER":
            case "PURCHASE":
            case "AP_INVOICE":
            case "PURCHASE_REQUISITION":
            case "RFQ":
            case "SUPPLIER_QUOTATION":
            case "GOODS_RECEIPT":
            case "AP_PAYMENT":
                return "PURCHASE";
            case "EXPENSE_REQUEST":
            case "EXPENSE":
            case "EXPENSES":
                return "EXPENSES";
            case "REIMBURSEMENT":
            case "REIMBURSEMENTS":
                return "REIMBURSEMENTS";
            case "PAYMENT_VOUCHER":
            case "JOURNAL_ENTRY":
            case "FISCAL_YEAR":
                return "ACCOUNT";
            case "INVENTORY":
            case "STOCK_ADJUSTMENT":
            case "STOCK_TRANSFER":
            case "STOCK_MOVEMENT":
            case "OPENING_STOCK":
            case "STOCK_RESERVATION":
                return "INVENTORY";
            default:
                return "ACCOUNT";
        }
    }

    @Override
    public WorkflowTransactionDto submitWorkflow(UUID companyId, String documentType, UUID documentId,
            String documentNumber, String comments) {
        return submitWorkflow(companyId, documentType, documentId, documentNumber, comments, null, null, null);
    }

    @Override
    public WorkflowTransactionDto submitWorkflow(UUID companyId, String documentType, UUID documentId,
            String documentNumber, String comments, java.math.BigDecimal amount, UUID customerId,
            java.util.Map<String, Object> metadata) {
        UUID effectiveCompanyId = companyId != null ? companyId : TenantUtils.getCurrentCompanyId();
        UUID userId = CurrentUserContext.getUserId();
        String username = CurrentUserContext.getUsername();
        String fullName = CurrentUserContext.getUserFullName();
        String effectiveName = (fullName != null && !fullName.isBlank()) ? fullName : username;

        Map<String, Object> enrichedMetadata = metadata != null ? new HashMap<>(metadata) : new HashMap<>();
        if (userId != null) {
            enrichedMetadata.putIfAbsent("createdById", userId.toString());
            enrichedMetadata.putIfAbsent("createdByUserId", userId.toString());
        }
        if (effectiveName != null && !effectiveName.isBlank()) {
            enrichedMetadata.putIfAbsent("createdByName", effectiveName);
            enrichedMetadata.putIfAbsent("initiatedByName", effectiveName);
        }

        WorkflowSubmitRequestDto payload = WorkflowSubmitRequestDto.builder()
                .companyId(effectiveCompanyId)
                .moduleName(resolveModuleName(documentType))
                .entityType(documentType)
                .entityId(documentId)
                .documentType(documentType)
                .documentId(documentId)
                .documentNumber(documentNumber)
                .callbackUrl(callbackBaseUrl + "/api/v1/account/workflow/callback")
                .initiatedBy(userId)
                .initiatedByName(effectiveName)
                .comments(comments)
                .amount(amount)
                .customerId(customerId)
                .metadata(enrichedMetadata)
                .build();

        ApiResponse<WorkflowTransactionDto> response = feignClient.submitWorkflow(new ApiRequest<>(payload));
        if (response == null || !response.isSuccess() || response.getData() == null) {
            String errorMsg = response != null ? response.getMessage() : "Unknown error";
            log.error("Failed to submit workflow to workflow-service: {}", errorMsg);
            throw new BadRequestException("Failed to initiate workflow: " + errorMsg);
        }
        return response.getData();
    }

    @Override
    public WorkflowTransactionDto getWorkflow(UUID transactionId) {
        UUID companyId = TenantUtils.getCurrentCompanyId();
        ApiResponse<WorkflowTransactionDto> response = feignClient.getTransaction(transactionId, companyId);
        return response != null ? response.getData() : null;
    }

    @Override
    public WorkflowTransactionDto getWorkflowByDocument(UUID companyId, String documentType, UUID documentId) {
        UUID effectiveCompanyId = companyId != null ? companyId : TenantUtils.getCurrentCompanyId();
        ApiResponse<WorkflowTransactionDto> response = feignClient.getTransactionByDocument(effectiveCompanyId,
                documentType, documentId);
        return response != null ? response.getData() : null;
    }

    @Override
    public boolean hasActiveWorkflow(UUID companyId, String documentType) {
        try {
            UUID effectiveCompanyId = companyId != null ? companyId : TenantUtils.getCurrentCompanyId();
            ApiResponse<com.erp.account.integration.workflow.dto.WorkflowDefinitionDto> response = feignClient
                    .getActiveDefinition(effectiveCompanyId, resolveModuleName(documentType), documentType);
            if (response != null && response.isSuccess() && response.getData() != null
                    && Boolean.TRUE.equals(response.getData().getIsActive())) {
                return true;
            }
            // Fallback check without explicit module name constraint
            response = feignClient.getActiveDefinition(effectiveCompanyId, null, documentType);
            return response != null && response.isSuccess() && response.getData() != null
                    && Boolean.TRUE.equals(response.getData().getIsActive());
        } catch (Exception e) {
            log.debug("No active workflow definition for documentType {} in company {}: {}", documentType, companyId,
                    e.getMessage());
            return false;
        }
    }

    @Override
    public WorkflowTaskDto approveTask(UUID taskId, String comments) {
        WorkflowActionRequestDto payload = WorkflowActionRequestDto.builder()
                .taskId(taskId)
                .comments(comments)
                .build();

        ApiResponse<WorkflowTaskDto> response = feignClient.approveTask(taskId, new ApiRequest<>(payload));
        if (response == null || !response.isSuccess()) {
            throw new BadRequestException(
                    "Failed to approve task: " + (response != null ? response.getMessage() : "error"));
        }
        return response.getData();
    }

    @Override
    public WorkflowTaskDto rejectTask(UUID taskId, String comments) {
        WorkflowActionRequestDto payload = WorkflowActionRequestDto.builder()
                .taskId(taskId)
                .comments(comments)
                .reason(comments)
                .build();

        ApiResponse<WorkflowTaskDto> response = feignClient.rejectTask(taskId, new ApiRequest<>(payload));
        if (response == null || !response.isSuccess()) {
            throw new BadRequestException(
                    "Failed to reject task: " + (response != null ? response.getMessage() : "error"));
        }
        return response.getData();
    }

    @Override
    public WorkflowTaskDto returnTask(UUID taskId, String comments) {
        WorkflowActionRequestDto payload = WorkflowActionRequestDto.builder()
                .taskId(taskId)
                .comments(comments)
                .reason(comments)
                .build();

        ApiResponse<WorkflowTaskDto> response = feignClient.returnTask(taskId, new ApiRequest<>(payload));
        if (response == null || !response.isSuccess()) {
            throw new BadRequestException(
                    "Failed to return task: " + (response != null ? response.getMessage() : "error"));
        }
        return response.getData();
    }

    @Override
    public WorkflowTaskDto delegateTask(UUID taskId, UUID targetUserId, String comments) {
        WorkflowActionRequestDto payload = WorkflowActionRequestDto.builder()
                .taskId(taskId)
                .targetUserId(targetUserId)
                .comments(comments)
                .build();

        ApiResponse<WorkflowTaskDto> response = feignClient.delegateTask(taskId, new ApiRequest<>(payload));
        if (response == null || !response.isSuccess()) {
            throw new BadRequestException(
                    "Failed to delegate task: " + (response != null ? response.getMessage() : "error"));
        }
        return response.getData();
    }

    @Override
    public WorkflowTransactionDto cancelWorkflow(UUID transactionId, String reason) {
        WorkflowActionRequestDto payload = WorkflowActionRequestDto.builder()
                .reason(reason)
                .build();

        ApiResponse<WorkflowTransactionDto> response = feignClient.cancelWorkflow(transactionId,
                new ApiRequest<>(payload));
        if (response == null || !response.isSuccess()) {
            throw new BadRequestException(
                    "Failed to cancel workflow: " + (response != null ? response.getMessage() : "error"));
        }
        return response.getData();
    }

    @Override
    public void publishDomainEvent(UUID companyId, String eventName, String documentType, UUID documentId, String documentNumber, Map<String, Object> payload) {
        if (companyId == null || eventName == null) {
            return;
        }
        try {
            Map<String, Object> requestData = new HashMap<>();
            requestData.put("eventName", eventName);
            requestData.put("documentType", documentType);
            requestData.put("documentId", documentId != null ? documentId.toString() : null);
            requestData.put("documentNumber", documentNumber);
            requestData.put("sourceService", "account-main");
            requestData.put("payload", payload != null ? payload : Collections.emptyMap());

            log.info("Publishing Accounting domain event '{}' to workflow-service: [doc: {}]", eventName, documentNumber);
            feignClient.publishDomainEvent(companyId, internalServiceToken, new ApiRequest<>(requestData));
        } catch (Exception e) {
            log.warn("Could not publish Accounting domain event to workflow-service (non-blocking): {}", e.getMessage());
        }
    }

    @Override
    public void provisionDefaultAutomationWorkflows(UUID companyId) {
        if (companyId == null) {
            return;
        }
        try {
            feignClient.provisionDefaultAutomationWorkflows(companyId, internalServiceToken, companyId);
        } catch (Exception e) {
            log.debug("Non-blocking failure triggering default automation workflows for company {}: {}",
                    companyId, e.getMessage());
        }
    }
}
