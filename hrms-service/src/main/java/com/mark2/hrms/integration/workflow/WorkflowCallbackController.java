package com.mark2.hrms.integration.workflow;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.integration.workflow.dto.WorkflowCallbackPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/hr/workflow", "/api/v1/hr/workflow"})
@RequiredArgsConstructor
@Slf4j
public class WorkflowCallbackController {

    private final HrWorkflowIntegrationService workflowIntegrationService;

    @Value("${workflow.callback.secret:erp-workflow-internal-callback-secret}")
    private String expectedSecret;

    @PostMapping({"/callback", ""})
    public ResponseEntity<ApiResponse<Void>> handleWorkflowCallback(
            @RequestHeader(value = "X-Workflow-Secret", required = false) String secretHeader,
            @RequestBody WorkflowCallbackPayload event) {

        if (!StringUtils.hasText(expectedSecret) || !StringUtils.hasText(secretHeader) || !expectedSecret.equals(secretHeader)) {
            log.warn("Unauthorized workflow callback attempt");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(HttpStatus.UNAUTHORIZED.value(),
                            "Unauthorized: Invalid workflow callback secret",
                            List.of("Invalid X-Workflow-Secret")));
        }

        log.info("Received workflow callback: transactionId={}, eventType={}, docType={}, docId={}, status={}",
                event != null ? event.getTransactionId() : null,
                event != null ? event.getEventType() : null,
                event != null ? event.getDocumentType() : null,
                event != null ? event.getDocumentId() : null,
                event != null ? event.getStatus() : null);

        workflowIntegrationService.handleCallback(event);
        return ResponseEntity.ok(ApiResponse.ok(null, "Workflow event handled successfully"));
    }
}
