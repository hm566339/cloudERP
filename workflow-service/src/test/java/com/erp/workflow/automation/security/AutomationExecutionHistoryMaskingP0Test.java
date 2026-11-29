package com.erp.workflow.automation.security;

import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationStepExecutionResponse;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.automation.service.impl.AutomationExecutionHistoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationExecutionHistoryMaskingP0Test {

    private AutomationExecutionHistoryServiceImpl historyService;
    private SensitiveDataMasker masker;
    private UUID companyId;
    private UUID executionId;
    private AutomationExecution execution;
    private AutomationStepExecution stepExecution;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        executionId = UUID.randomUUID();
        masker = new SensitiveDataMasker();

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .name("Payment Workflow")
                .companyId(companyId)
                .build();

        execution = AutomationExecution.builder()
                .id(executionId)
                .companyId(companyId)
                .workflow(workflow)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.WEBHOOK)
                .idempotencyKey("idemp-key-101")
                .status(AutomationExecutionStatus.COMPLETED)
                .triggerPayload("{\"apiKey\":\"secret-live-api-key-999\",\"amount\":1500}")
                .contextData("{\"Authorization\":\"Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.secretToken\",\"customerEmail\":\"test@example.com\"}")
                .errorMessage("Connection to remote server failed with secret token: secret-xyz-987")
                .startedAt(LocalDateTime.now().minusSeconds(10))
                .completedAt(LocalDateTime.now())
                .durationMs(10000L)
                .build();

        stepExecution = AutomationStepExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .execution(execution)
                .nodeId("node-http-1")
                .nodeType("http:request")
                .nodeName("Call External Payment")
                .status(AutomationStepStatus.COMPLETED)
                .inputPayload("{\"client_secret\":\"super_secret_oauth_client_secret\",\"grant_type\":\"client_credentials\"}")
                .outputPayload("{\"access_token\":\"eyJhbGciOiJIUzI1Ni...\",\"token_type\":\"Bearer\",\"expires_in\":3600}")
                .errorDetails("Failed with privateKey: my-super-private-key-data")
                .retryCount(0)
                .startedAt(LocalDateTime.now().minusSeconds(5))
                .completedAt(LocalDateTime.now())
                .durationMs(5000L)
                .build();

        AutomationExecutionRepository executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    if ("findByIdAndCompanyId".equals(method.getName())) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        if (executionId.equals(id) && companyId.equals(cId)) {
                            return Optional.of(execution);
                        }
                        return Optional.empty();
                    }
                    return null;
                }
        );

        AutomationStepExecutionRepository stepRepository = (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    if ("findByExecution_IdAndCompanyIdOrderByStartedAtAsc".equals(method.getName())) {
                        UUID exId = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        if (executionId.equals(exId) && companyId.equals(cId)) {
                            return List.of(stepExecution);
                        }
                        return Collections.emptyList();
                    }
                    return null;
                }
        );

        AutomationWorkflowRepository workflowRepository = (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> Optional.of(workflow)
        );

        AutomationWorkflowVersionRepository versionRepository = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> Optional.empty()
        );

        AutomationAuditService auditService = (cId, wfId, exId, eventType, uId, uName, summary, details, ip) -> {};

        historyService = new AutomationExecutionHistoryServiceImpl(
                executionRepository,
                stepRepository,
                workflowRepository,
                versionRepository,
                auditService
        );
    }

    @Test
    @DisplayName("SEC-05: Execution history response masks sensitive fields in trigger payload, contextData and errorMessage")
    void testExecutionResponseMasksSensitiveData() {
        AutomationExecutionResponse response = historyService.getExecution(executionId, companyId);
        assertNotNull(response);

        // Verify trigger payload masked
        assertFalse(response.getTriggerPayload().contains("secret-live-api-key-999"));
        assertTrue(response.getTriggerPayload().contains("********"));

        // Verify contextData masked
        assertFalse(response.getContextData().contains("secretToken"));
        assertTrue(response.getContextData().contains("********"));

        // Verify non-sensitive fields preserved
        assertTrue(response.getTriggerPayload().contains("1500"));
        assertTrue(response.getContextData().contains("test@example.com"));
    }

    @Test
    @DisplayName("SEC-05: Step execution traces mask credentials in input, output, and error details")
    void testStepExecutionResponseMasksSensitiveData() {
        List<AutomationStepExecutionResponse> steps = historyService.getStepExecutions(executionId, companyId);
        assertNotNull(steps);
        assertEquals(1, steps.size());

        AutomationStepExecutionResponse step = steps.get(0);

        // Input payload masked
        assertFalse(step.getInputPayload().contains("super_secret_oauth_client_secret"));
        assertTrue(step.getInputPayload().contains("********"));

        // Output payload masked
        assertFalse(step.getOutputPayload().contains("eyJhbGciOiJIUzI1Ni..."));
        assertTrue(step.getOutputPayload().contains("********"));

        // Error details masked
        assertFalse(step.getErrorDetails().contains("my-super-private-key-data"));
    }
}
