package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationStepExecutionResponse;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.service.impl.AutomationExecutionHistoryServiceImpl;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationExecutionHistoryServiceTest {

    private AutomationExecutionRepository executionRepository;
    private AutomationStepExecutionRepository stepExecutionRepository;
    private AutomationWorkflowRepository workflowRepository;
    private AutomationWorkflowVersionRepository versionRepository;
    private AutomationAuditService auditService;
    private AutomationExecutionHistoryServiceImpl executionService;

    private Map<UUID, AutomationWorkflow> workflowStore;
    private Map<UUID, AutomationWorkflowVersion> versionStore;
    private Map<UUID, AutomationExecution> executionStore;
    private List<AutomationStepExecution> stepStore;
    private List<String> auditLogs;

    private UUID companyId;
    private UUID userId;
    private String username;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        userId = UUID.randomUUID();
        username = "admin";
        workflowStore = new HashMap<>();
        versionStore = new HashMap<>();
        executionStore = new HashMap<>();
        stepStore = new ArrayList<>();
        auditLogs = new ArrayList<>();

        workflowRepository = (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("findByIdAndCompanyIdAndIsDeletedFalse".equals(name)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationWorkflow w = workflowStore.get(id);
                        if (w != null && cId.equals(w.getCompanyId()) && !Boolean.TRUE.equals(w.getIsDeleted())) {
                            return Optional.of(w);
                        }
                        return Optional.empty();
                    }
                    return null;
                }
        );

        versionRepository = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("findByWorkflow_IdAndVersionNumberAndCompanyId".equals(name)) {
                        UUID wfId = (UUID) args[0];
                        Integer vNum = (Integer) args[1];
                        UUID cId = (UUID) args[2];
                        return versionStore.values().stream()
                                .filter(v -> wfId.equals(v.getWorkflow().getId()) && vNum.equals(v.getVersionNumber()) && cId.equals(v.getCompanyId()))
                                .findFirst();
                    }
                    return null;
                }
        );

        executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationExecution e = (AutomationExecution) args[0];
                        if (e.getId() == null) {
                            e.setId(UUID.randomUUID());
                        }
                        executionStore.put(e.getId(), e);
                        return e;
                    } else if ("findByIdAndCompanyId".equals(name)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationExecution e = executionStore.get(id);
                        if (e != null && cId.equals(e.getCompanyId())) {
                            return Optional.of(e);
                        }
                        return Optional.empty();
                    } else if ("findByCompanyIdAndIdempotencyKey".equals(name)) {
                        UUID cId = (UUID) args[0];
                        String key = (String) args[1];
                        return executionStore.values().stream()
                                .filter(e -> cId.equals(e.getCompanyId()) && key.equals(e.getIdempotencyKey()))
                                .findFirst();
                    }
                    return null;
                }
        );

        stepExecutionRepository = (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("findByExecution_IdAndCompanyIdOrderByStartedAtAsc".equals(name)) {
                        UUID exId = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        return stepStore.stream()
                                .filter(s -> exId.equals(s.getExecution().getId()) && cId.equals(s.getCompanyId()))
                                .toList();
                    }
                    return null;
                }
        );

        auditService = (cId, wfId, exId, eventType, uId, uName, summary, details, ip) -> {
            auditLogs.add(eventType + ": " + summary);
        };

        executionService = new AutomationExecutionHistoryServiceImpl(
                executionRepository,
                stepExecutionRepository,
                workflowRepository,
                versionRepository,
                auditService
        );
    }

    @Test
    void testTriggerExecution_Success() {
        UUID workflowId = UUID.randomUUID();
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(workflowId)
                .companyId(companyId)
                .name("Order Automation")
                .publishedVersion(1)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflowId, workflow);

        AutomationWorkflowVersion version = AutomationWorkflowVersion.builder()
                .id(UUID.randomUUID())
                .workflow(workflow)
                .versionNumber(1)
                .companyId(companyId)
                .build();
        versionStore.put(version.getId(), version);

        TriggerAutomationExecutionRequest request = TriggerAutomationExecutionRequest.builder()
                .triggerSource(AutomationTriggerSource.MANUAL_TEST)
                .triggerPayload("{\"orderId\":\"1001\"}")
                .build();

        AutomationExecutionResponse response = executionService.triggerExecution(workflowId, companyId, request, userId, username);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals(AutomationExecutionStatus.QUEUED, response.getStatus());
        assertEquals(1, response.getVersionNumber());
        assertEquals(AutomationTriggerSource.MANUAL_TEST, response.getTriggerSource());
        assertEquals(1, executionStore.size());
        assertTrue(auditLogs.get(0).contains("EXECUTION_TRIGGERED"));
    }

    @Test
    void testTriggerExecution_Idempotent_ReturnsExisting() {
        UUID workflowId = UUID.randomUUID();
        String idempotencyKey = "unique-key-xyz";

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(workflowId)
                .companyId(companyId)
                .name("Order Automation")
                .publishedVersion(1)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflowId, workflow);

        AutomationExecution existing = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .workflow(workflow)
                .companyId(companyId)
                .versionNumber(1)
                .idempotencyKey(idempotencyKey)
                .status(AutomationExecutionStatus.COMPLETED)
                .build();
        executionStore.put(existing.getId(), existing);

        TriggerAutomationExecutionRequest request = TriggerAutomationExecutionRequest.builder()
                .idempotencyKey(idempotencyKey)
                .build();

        AutomationExecutionResponse response = executionService.triggerExecution(workflowId, companyId, request, userId, username);

        assertNotNull(response);
        assertEquals(existing.getId(), response.getId());
        assertEquals(AutomationExecutionStatus.COMPLETED, response.getStatus());
        assertEquals(1, executionStore.size()); // No new record added
    }

    @Test
    void testGetStepExecutions_TenantIsolation() {
        UUID executionId = UUID.randomUUID();
        UUID otherCompanyId = UUID.randomUUID();

        // Execution exists under companyId
        AutomationWorkflow workflow = AutomationWorkflow.builder().id(UUID.randomUUID()).name("WF").build();
        AutomationExecution execution = AutomationExecution.builder()
                .id(executionId)
                .companyId(companyId)
                .workflow(workflow)
                .build();
        executionStore.put(executionId, execution);

        // Attempt to fetch steps using otherCompanyId -> fails
        assertThrows(ResourceNotFoundException.class, () ->
                executionService.getStepExecutions(executionId, otherCompanyId));
    }

    @Test
    void testCancelExecution_Success() {
        UUID executionId = UUID.randomUUID();
        AutomationWorkflow workflow = AutomationWorkflow.builder().id(UUID.randomUUID()).name("WF").build();
        AutomationExecution execution = AutomationExecution.builder()
                .id(executionId)
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.RUNNING)
                .startedAt(LocalDateTime.now().minusSeconds(5))
                .build();
        executionStore.put(executionId, execution);

        AutomationExecutionResponse response = executionService.cancelExecution(executionId, companyId, userId, username);

        assertEquals(AutomationExecutionStatus.CANCELLED, response.getStatus());
        assertNotNull(response.getCompletedAt());
        assertTrue(auditLogs.get(0).contains("EXECUTION_CANCELLED"));
    }

    @Test
    void testCancelExecution_AlreadyCompleted_ThrowsException() {
        UUID executionId = UUID.randomUUID();
        AutomationWorkflow workflow = AutomationWorkflow.builder().id(UUID.randomUUID()).name("WF").build();
        AutomationExecution execution = AutomationExecution.builder()
                .id(executionId)
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.COMPLETED)
                .build();
        executionStore.put(executionId, execution);

        assertThrows(WorkflowValidationException.class, () ->
                executionService.cancelExecution(executionId, companyId, userId, username));
    }
}
