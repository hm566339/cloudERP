package com.mark2.hrms.integration.workflow;

import com.mark2.hrms.common.logging.CorrelationMdcFilter;
import com.mark2.hrms.common.web.BusinessRuleException;
import org.slf4j.MDC;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.config.security.CurrentUserContext;
import com.mark2.hrms.integration.workflow.dto.WorkflowSubmitRequest;
import com.mark2.hrms.integration.workflow.dto.WorkflowTransactionResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

@Service
@Slf4j
public class WorkflowServiceClient {

    private final RestClient restClient;

    @Value("${app.service-auth.internal-token:mark2-internal-comm-secret-token}")
    private String internalServiceToken;

    public WorkflowServiceClient(@Value("${workflow.service.base-url:http://localhost:8083}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public WorkflowTransactionResult submitTransaction(WorkflowSubmitRequest payload) {
        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri("/api/v1/workflow/transactions/submit")
                    .contentType(MediaType.APPLICATION_JSON);

            if (payload.getCompanyId() != null) {
                spec.header("X-Company-Id", payload.getCompanyId().toString());
            }
            UUID userId = CurrentUserContext.getUserId();
            if (userId != null) {
                spec.header("X-User-Id", userId.toString());
            }
            String username = CurrentUserContext.getUsername();
            if (StringUtils.hasText(username)) {
                spec.header("X-Username", username);
            }
            String correlationId = MDC.get(CorrelationMdcFilter.MDC_CORRELATION_ID);
            if (StringUtils.hasText(correlationId)) {
                spec.header(CorrelationMdcFilter.HEADER_CORRELATION_ID, correlationId);
            }
            String authHeader = extractAuthorizationHeader();
            if (StringUtils.hasText(authHeader)) {
                spec.header(HttpHeaders.AUTHORIZATION, authHeader);
            } else if (StringUtils.hasText(internalServiceToken)) {
                spec.header("X-Service-Token", internalServiceToken);
            }

            WorkflowTransactionResult.Wrapper response = spec
                    .body(new DataRequest<>(payload))
                    .retrieve()
                    .body(WorkflowTransactionResult.Wrapper.class);

            if (response == null || response.getData() == null) {
                throw new BusinessRuleException("Empty response from workflow-service on submit");
            }
            return response.getData();
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to submit workflow transaction for {} ({}): {}",
                    payload.getDocumentType(), payload.getDocumentId(), ex.getMessage());
            throw new BusinessRuleException("Workflow service submission failed: " + ex.getMessage());
        }
    }

    private String extractAuthorizationHeader() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            return req.getHeader(HttpHeaders.AUTHORIZATION);
        }
        return null;
    }

    public void publishDomainEvent(UUID companyId, String eventName, String documentType,
                                   UUID documentId, String documentNumber, java.util.Map<String, Object> payload) {
        try {
            RestClient.RequestBodySpec spec = restClient.post()
                    .uri("/api/v1/automation/workflows/events/publish")
                    .contentType(MediaType.APPLICATION_JSON);

            if (companyId != null) {
                spec.header("X-Company-Id", companyId.toString());
            }
            if (StringUtils.hasText(internalServiceToken)) {
                spec.header("X-Service-Token", internalServiceToken);
            }
            String correlationId = MDC.get(CorrelationMdcFilter.MDC_CORRELATION_ID);
            if (StringUtils.hasText(correlationId)) {
                spec.header(CorrelationMdcFilter.HEADER_CORRELATION_ID, correlationId);
            }

            java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("eventName", eventName);
            body.put("documentType", documentType);
            body.put("documentId", documentId != null ? documentId.toString() : null);
            body.put("documentNumber", documentNumber);
            body.put("sourceService", "hrms-service");
            body.put("payload", payload != null ? payload : java.util.Map.of());

            spec.body(new DataRequest<>(body))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.error("Failed to publish domain event {} to workflow-service Automation Studio: {}",
                    eventName, ex.getMessage());
            throw new BusinessRuleException("Automation Studio event publish failed: " + ex.getMessage());
        }
    }
}
