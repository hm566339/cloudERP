package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.CreateAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishDomainEventRequest;
import com.erp.workflow.automation.dto.request.UpdateAutomationWorkflowDraftRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationValidationResult;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.service.AutomationExecutionHistoryService;
import com.erp.workflow.automation.service.impl.AutomationWorkflowServiceImpl;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationWorkflowServiceTest {

    private AutomationWorkflowRepository workflowRepository;
    private AutomationWorkflowVersionRepository versionRepository;
    private AutomationAuditService auditService;
    private ObjectMapper objectMapper;
    private AutomationWorkflowServiceImpl workflowService;

    private Map<UUID, AutomationWorkflow> workflowStore;
    private Map<UUID, AutomationWorkflowVersion> versionStore;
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
        auditLogs = new ArrayList<>();
        objectMapper = new ObjectMapper();

        workflowRepository = (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationWorkflow w = (AutomationWorkflow) args[0];
                        if (w.getId() == null) {
                            w.setId(UUID.randomUUID());
                        }
                        workflowStore.put(w.getId(), w);
                        return w;
                    } else if ("findByIdAndCompanyIdAndIsDeletedFalse".equals(name)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationWorkflow w = workflowStore.get(id);
                        if (w != null && cId.equals(w.getCompanyId()) && !Boolean.TRUE.equals(w.getIsDeleted())) {
                            return Optional.of(w);
                        }
                        return Optional.empty();
                    } else if ("existsByCompanyIdAndNameAndIsDeletedFalse".equals(name)) {
                        UUID cId = (UUID) args[0];
                        String wfName = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && wfName.equalsIgnoreCase(w.getName()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    } else if ("existsByCompanyIdAndNameAndIdNotAndIsDeletedFalse".equals(name)) {
                        UUID cId = (UUID) args[0];
                        String wfName = (String) args[1];
                        UUID notId = (UUID) args[2];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && !notId.equals(w.getId()) && wfName.equalsIgnoreCase(w.getName()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    } else if ("findByCompanyIdAndStatusAndIsDeletedFalse".equals(name)) {
                        UUID cId = (UUID) args[0];
                        AutomationWorkflowStatus st = (AutomationWorkflowStatus) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> cId.equals(w.getCompanyId()) && w.getStatus() == st && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    return null;
                }
        );

        versionRepository = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationWorkflowVersion v = (AutomationWorkflowVersion) args[0];
                        if (v.getId() == null) {
                            v.setId(UUID.randomUUID());
                        }
                        versionStore.put(v.getId(), v);
                        return v;
                    } else if ("findByWorkflow_IdAndVersionNumberAndCompanyId".equals(name)) {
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

        auditService = (cId, wfId, exId, eventType, uId, uName, summary, details, ip) -> {
            auditLogs.add(eventType + ": " + summary);
        };

        workflowService = new AutomationWorkflowServiceImpl(workflowRepository, versionRepository, auditService, objectMapper);
    }

    @Test
    void testCreateWorkflow_Success() {
        CreateAutomationWorkflowRequest request = CreateAutomationWorkflowRequest.builder()
                .name("Order Automation")
                .description("Auto processes sales orders")
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .draftGraph("{\"nodes\":[{\"id\":\"t1\",\"type\":\"triggerNode\",\"data\":{\"nodeType\":\"trigger\"}}],\"edges\":[]}")
                .build();

        AutomationWorkflowResponse response = workflowService.createWorkflow(request, companyId, userId, username);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals("Order Automation", response.getName());
        assertEquals(AutomationWorkflowStatus.DRAFT, response.getStatus());
        assertEquals(companyId, response.getCompanyId());
        assertEquals(1, auditLogs.size());
        assertTrue(auditLogs.get(0).contains("WORKFLOW_CREATED"));
    }

    @Test
    void testCreateWorkflow_DuplicateName_ThrowsException() {
        // Pre-populate with existing name
        AutomationWorkflow existing = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Order Automation")
                .build();
        existing.setIsDeleted(false);
        workflowStore.put(existing.getId(), existing);

        CreateAutomationWorkflowRequest request = CreateAutomationWorkflowRequest.builder()
                .name("Order Automation")
                .build();

        assertThrows(WorkflowValidationException.class, () ->
                workflowService.createWorkflow(request, companyId, userId, username));
    }

    @Test
    void testGetWorkflow_TenantIsolation() {
        UUID otherCompanyId = UUID.randomUUID();
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(otherCompanyId) // Belongs to different company
                .name("Secret Flow")
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        // Attempt to fetch from companyId (not otherCompanyId)
        assertThrows(ResourceNotFoundException.class, () ->
                workflowService.getWorkflow(workflow.getId(), companyId));
    }

    @Test
    void testValidateWorkflow_ValidGraph() {
        String validGraph = "{\"nodes\":[" +
                "{\"id\":\"t1\",\"type\":\"triggerNode\",\"data\":{\"nodeType\":\"erpTrigger:sales:order\"}}," +
                "{\"id\":\"a1\",\"type\":\"actionNode\",\"data\":{\"nodeType\":\"erpAction:inv:reserve\"}}" +
                "],\"edges\":[" +
                "{\"id\":\"e1\",\"source\":\"t1\",\"target\":\"a1\"}" +
                "]}";

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Valid Graph Flow")
                .draftGraph(validGraph)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        AutomationValidationResult result = workflowService.validateWorkflow(workflow.getId(), companyId);

        assertTrue(result.isValid());
        assertEquals(2, result.getNodeCount());
        assertEquals(1, result.getEdgeCount());
        assertEquals("t1", result.getTriggerNodeId());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    void testValidateWorkflow_MissingTrigger_ReturnsInvalid() {
        String noTriggerGraph = "{\"nodes\":[" +
                "{\"id\":\"a1\",\"type\":\"actionNode\",\"data\":{\"nodeType\":\"erpAction:inv:reserve\"}}" +
                "],\"edges\":[]}";

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("No Trigger")
                .draftGraph(noTriggerGraph)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        AutomationValidationResult result = workflowService.validateWorkflow(workflow.getId(), companyId);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Trigger node")));
    }

    @Test
    void testValidateWorkflow_SelfLoop_ReturnsInvalid() {
        String selfLoopGraph = "{\"nodes\":[" +
                "{\"id\":\"t1\",\"type\":\"triggerNode\",\"data\":{\"nodeType\":\"trigger\"}}" +
                "],\"edges\":[" +
                "{\"id\":\"e1\",\"source\":\"t1\",\"target\":\"t1\"}" +
                "]}";

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Loop")
                .draftGraph(selfLoopGraph)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        AutomationValidationResult result = workflowService.validateWorkflow(workflow.getId(), companyId);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Self-loop")));
    }

    @Test
    void testPublishWorkflow_Success_IncrementsVersion() {
        String validGraph = "{\"nodes\":[{\"id\":\"t1\",\"type\":\"triggerNode\",\"data\":{\"nodeType\":\"trigger\"}}],\"edges\":[]}";
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Publishable Flow")
                .status(AutomationWorkflowStatus.DRAFT)
                .draftGraph(validGraph)
                .publishedVersion(2)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        PublishAutomationWorkflowRequest publishReq = PublishAutomationWorkflowRequest.builder()
                .changeSummary("V3 with updated nodes")
                .activateImmediately(true)
                .build();

        AutomationWorkflowResponse response = workflowService.publishWorkflow(workflow.getId(), companyId, publishReq, userId, username);

        assertNotNull(response);
        assertEquals(3, response.getPublishedVersion()); // 2 + 1 = 3
        assertEquals(AutomationWorkflowStatus.ACTIVE, response.getStatus());
        assertEquals(1, versionStore.size());
    }

    @Test
    void testArchiveWorkflow_Success() {
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("To Archive")
                .status(AutomationWorkflowStatus.ACTIVE)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        AutomationWorkflowResponse response = workflowService.archiveWorkflow(workflow.getId(), companyId, userId, username);

        assertEquals(AutomationWorkflowStatus.ARCHIVED, response.getStatus());
        assertTrue(auditLogs.stream().anyMatch(l -> l.contains("WORKFLOW_ARCHIVED")));
    }

    @Test
    void testToggleActive_RequiresPublishedVersion() {
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Never Published")
                .status(AutomationWorkflowStatus.DRAFT)
                .publishedVersion(null)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        assertThrows(WorkflowValidationException.class, () ->
                workflowService.toggleActive(workflow.getId(), companyId, userId, username));
    }

    @Test
    void testDuplicateWorkflow_Success() {
        AutomationWorkflow source = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Original Flow")
                .description("Source description")
                .status(AutomationWorkflowStatus.ACTIVE)
                .draftGraph("{\"nodes\":[],\"edges\":[]}")
                .publishedVersion(4)
                .build();
        source.setIsDeleted(false);
        workflowStore.put(source.getId(), source);

        AutomationWorkflowResponse duplicate = workflowService.duplicateWorkflow(source.getId(), companyId, "Duplicated Flow", userId, username);

        assertNotNull(duplicate);
        assertNotEquals(source.getId(), duplicate.getId());
        assertEquals("Duplicated Flow", duplicate.getName());
        assertEquals(AutomationWorkflowStatus.DRAFT, duplicate.getStatus()); // Reset to draft
        assertNull(duplicate.getPublishedVersion()); // Reset version
    }

    @Test
    void testTriggerWorkflowsByEvent_Success() {
        // Setup an active workflow with ERP_EVENT trigger listening for sales.order.approved
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Post-Approval SO Pipeline")
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .triggerConfig("{\"eventName\":\"sales.order.approved\",\"documentType\":\"SALES_ORDER\"}")
                .draftGraph("{\"nodes\":[{\"id\":\"t1\",\"data\":{\"nodeType\":\"trigger:event\",\"configuration\":{\"eventName\":\"sales.order.approved\"}}}],\"edges\":[]}")
                .publishedVersion(1)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        // Setup a mock AutomationExecutionHistoryService
        AutomationExecutionHistoryService mockExecutionService = (AutomationExecutionHistoryService) Proxy.newProxyInstance(
                AutomationExecutionHistoryService.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionHistoryService.class},
                (proxy, method, args) -> {
                    if ("triggerExecution".equals(method.getName()) || "triggerInternalEventExecution".equals(method.getName())) {
                        UUID wfId = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        return AutomationExecutionResponse.builder()
                                .id(UUID.randomUUID())
                                .workflowId(wfId)
                                .companyId(cId)
                                .versionNumber(1)
                                .status(com.erp.workflow.automation.enums.AutomationExecutionStatus.QUEUED)
                                .startedAt(LocalDateTime.now())
                                .build();
                    }
                    return null;
                }
        );
        workflowService.setExecutionHistoryService(mockExecutionService);

        PublishDomainEventRequest request = PublishDomainEventRequest.builder()
                .eventName("sales.order.approved")
                .documentType("SALES_ORDER")
                .documentId("12345678-1234-1234-1234-123456789012")
                .documentNumber("SO-2026-001")
                .sourceService("account-main")
                .payload(Map.of("amount", 50000, "customer", "Acme Global"))
                .build();

        List<AutomationExecutionResponse> executions = workflowService.triggerWorkflowsByEvent(companyId, request, userId, username);

        assertNotNull(executions);
        assertEquals(1, executions.size());
        assertEquals(workflow.getId(), executions.get(0).getWorkflowId());
    }

    @Test
    void testTriggerWorkflowsByEvent_MatchesEventTypeWithNormalization() {
        // Setup an active workflow with trigger:event node having eventType='SALES_ORDER_CREATED'
        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("ERP Sales Order Automation")
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .triggerConfig("{\"eventType\":\"SALES_ORDER_CREATED\"}")
                .draftGraph("{\"nodes\":[{\"id\":\"trigger_1\",\"data\":{\"nodeType\":\"trigger:event\",\"configuration\":{\"eventType\":\"SALES_ORDER_CREATED\"}}}],\"edges\":[]}")
                .publishedVersion(1)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        AutomationExecutionHistoryService mockExecutionService = (AutomationExecutionHistoryService) Proxy.newProxyInstance(
                AutomationExecutionHistoryService.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionHistoryService.class},
                (proxy, method, args) -> {
                    if ("triggerExecution".equals(method.getName()) || "triggerInternalEventExecution".equals(method.getName())) {
                        UUID wfId = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        return AutomationExecutionResponse.builder()
                                .id(UUID.randomUUID())
                                .workflowId(wfId)
                                .companyId(cId)
                                .versionNumber(1)
                                .status(com.erp.workflow.automation.enums.AutomationExecutionStatus.QUEUED)
                                .startedAt(LocalDateTime.now())
                                .build();
                    }
                    return null;
                }
        );
        workflowService.setExecutionHistoryService(mockExecutionService);

        // Event emitted with dot-separated notation sales.order.created
        PublishDomainEventRequest request = PublishDomainEventRequest.builder()
                .eventName("sales.order.created")
                .documentType("SALES_ORDER")
                .documentId("3fa85f64-5717-4562-b3fc-2c963f66afa6")
                .documentNumber("SO-2026-0881")
                .sourceService("sales-crm")
                .payload(Map.of("customerId", UUID.randomUUID().toString(), "amount", 118000.00))
                .build();

        List<AutomationExecutionResponse> executions = workflowService.triggerWorkflowsByEvent(companyId, request, userId, username);

        assertNotNull(executions);
        assertEquals(1, executions.size());
        assertEquals(workflow.getId(), executions.get(0).getWorkflowId());
    }

    @Test
    void testTriggerWorkflowsByEvent_SerializedFlatGraphFormat_AndFilterExpression() {
        // Matches frontend graphSerialization.js output: node uses top-level "type" & "configuration"
        String flatGraph = "{\"schemaVersion\":\"1.0\",\"nodes\":[" +
                "{\"id\":\"trigger_1\",\"type\":\"trigger:event\",\"label\":\"ERP Domain Event\"," +
                "\"configuration\":{\"eventType\":\"SALES_ORDER_CREATED\",\"filterExpression\":\"$trigger.amount > 50000\"}}" +
                "],\"edges\":[]}";

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Flat Graph Sales Order Automation")
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(AutomationTriggerType.MANUAL) // Even if initially created as MANUAL, updateDraft syncs it
                .draftGraph("{\"nodes\":[],\"edges\":[]}")
                .publishedVersion(1)
                .build();
        workflow.setIsDeleted(false);
        workflowStore.put(workflow.getId(), workflow);

        UpdateAutomationWorkflowDraftRequest draftUpdate = UpdateAutomationWorkflowDraftRequest.builder()
                .draftGraph(flatGraph)
                .build();
        AutomationWorkflowResponse updated = workflowService.updateDraft(workflow.getId(), companyId, draftUpdate, userId, username);
        assertEquals(AutomationTriggerType.ERP_EVENT, updated.getTriggerType());
        assertNotNull(updated.getTriggerConfig());
        assertTrue(updated.getTriggerConfig().contains("SALES_ORDER_CREATED"));

        AutomationExecutionHistoryService mockExecutionService = (AutomationExecutionHistoryService) Proxy.newProxyInstance(
                AutomationExecutionHistoryService.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionHistoryService.class},
                (proxy, method, args) -> {
                    if ("triggerExecution".equals(method.getName()) || "triggerInternalEventExecution".equals(method.getName())) {
                        return AutomationExecutionResponse.builder()
                                .id(UUID.randomUUID())
                                .workflowId((UUID) args[0])
                                .companyId((UUID) args[1])
                                .versionNumber(1)
                                .status(com.erp.workflow.automation.enums.AutomationExecutionStatus.QUEUED)
                                .startedAt(LocalDateTime.now())
                                .build();
                    }
                    return null;
                }
        );
        workflowService.setExecutionHistoryService(mockExecutionService);

        // 1. Wrong event name should NOT match
        PublishDomainEventRequest wrongEvent = PublishDomainEventRequest.builder()
                .eventName("sales.invoice.generated")
                .documentType("SALES_INVOICE")
                .payload(Map.of("amount", 75000))
                .build();
        assertTrue(workflowService.triggerWorkflowsByEvent(companyId, wrongEvent, userId, username).isEmpty());

        // 2. Matching event below filter threshold (25000 <= 50000) should NOT trigger
        PublishDomainEventRequest belowThreshold = PublishDomainEventRequest.builder()
                .eventName("sales.order.created")
                .documentType("SALES_ORDER")
                .payload(Map.of("amount", 25000))
                .build();
        assertTrue(workflowService.triggerWorkflowsByEvent(companyId, belowThreshold, userId, username).isEmpty());

        // 3. Matching event above filter threshold (75000 > 50000) SHOULD trigger
        PublishDomainEventRequest aboveThreshold = PublishDomainEventRequest.builder()
                .eventName("sales.order.created")
                .documentType("SALES_ORDER")
                .documentId(UUID.randomUUID().toString())
                .documentNumber("SO-2026-0999")
                .payload(Map.of("amount", 75000))
                .build();
        List<AutomationExecutionResponse> triggered = workflowService.triggerWorkflowsByEvent(companyId, aboveThreshold, userId, username);
        assertEquals(1, triggered.size());
    }
}
