package com.erp.workflow.automation;

import com.erp.workflow.automation.compiler.DagCompiler;
import com.erp.workflow.automation.compiler.model.CompiledDag;
import com.erp.workflow.automation.dto.request.PublishDomainEventRequest;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.SystemTemplateSyncResultResponse;
import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.handlers.*;
import com.erp.workflow.automation.engine.runtime.AutomationRecoveryService;
import com.erp.workflow.automation.engine.runtime.DurableExecutionCoordinator;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.*;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.automation.service.impl.AutomationExecutionHistoryServiceImpl;
import com.erp.workflow.automation.service.impl.AutomationWorkflowServiceImpl;
import com.erp.workflow.automation.service.impl.SystemAdminAutomationTemplateServiceImpl;
import com.erp.workflow.dto.request.SubmitWorkflowRequest;
import com.erp.workflow.dto.response.WorkflowTransactionResponse;
import com.erp.workflow.dto.sso.CompanyRoleMappingDto;
import com.erp.workflow.security.CurrentUserContext;
import com.erp.workflow.security.sso.SsoService;
import com.erp.workflow.service.WorkflowExecutionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MultiTenantAutomationAuditTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UUID companyA = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final UUID companyB = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private Map<UUID, AutomationWorkflow> workflowStore;
    private Map<UUID, AutomationWorkflowVersion> versionStore;
    private Map<UUID, AutomationExecution> executionStore;
    private Map<UUID, AutomationStepExecution> stepStore;
    private List<SubmitWorkflowRequest> submittedApprovals;

    private AutomationWorkflowRepository workflowRepo;
    private AutomationWorkflowVersionRepository versionRepo;
    private AutomationExecutionRepository executionRepo;
    private AutomationStepExecutionRepository stepRepo;
    private SystemAdminAutomationTemplateServiceImpl templateService;
    private AutomationWorkflowServiceImpl workflowService;
    private AutomationExecutionHistoryServiceImpl executionHistoryService;
    private DurableExecutionCoordinator coordinator;
    private DagCompiler dagCompiler;
    private AutomationSecurityService securityService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();

        workflowStore = new LinkedHashMap<>();
        versionStore = new LinkedHashMap<>();
        executionStore = new LinkedHashMap<>();
        stepStore = new LinkedHashMap<>();
        submittedApprovals = new ArrayList<>();

        workflowRepo = createWorkflowRepoProxy();
        versionRepo = createVersionRepoProxy();
        executionRepo = createExecutionRepoProxy();
        stepRepo = createStepRepoProxy();

        AutomationBranchCoordinationRepository branchRepo = (AutomationBranchCoordinationRepository) Proxy.newProxyInstance(
                AutomationBranchCoordinationRepository.class.getClassLoader(),
                new Class<?>[]{AutomationBranchCoordinationRepository.class},
                (p, m, a) -> Optional.empty()
        );
        AutomationAuditService auditService = (AutomationAuditService) Proxy.newProxyInstance(
                AutomationAuditService.class.getClassLoader(),
                new Class<?>[]{AutomationAuditService.class},
                (p, m, a) -> null
        );
        SsoService ssoService = (SsoService) Proxy.newProxyInstance(
                SsoService.class.getClassLoader(),
                new Class<?>[]{SsoService.class},
                (p, m, a) -> {
                    if ("getActiveOrganizationIds".equals(m.getName())) {
                        return List.of(UUID.randomUUID());
                    }
                    if ("getCompanyRoleMappings".equals(m.getName())) {
                        return List.of(
                                CompanyRoleMappingDto.builder().companyId(companyA).companyCode("COMP-A").build(),
                                CompanyRoleMappingDto.builder().companyId(companyB).companyCode("COMP-B").build()
                        );
                    }
                    return null;
                }
        );

        RestrictedExpressionEvaluator evaluator = new RestrictedExpressionEvaluator();
        dagCompiler = new DagCompiler(objectMapper);

        ErpActionNodeHandler erpHandler = new ErpActionNodeHandler(evaluator);
        erpHandler.setWorkflowExecutionService((WorkflowExecutionService) Proxy.newProxyInstance(
                WorkflowExecutionService.class.getClassLoader(),
                new Class<?>[]{WorkflowExecutionService.class},
                (p, m, a) -> {
                    if ("submitWorkflow".equals(m.getName())) {
                        SubmitWorkflowRequest req = (SubmitWorkflowRequest) a[0];
                        submittedApprovals.add(req);
                        return WorkflowTransactionResponse.builder()
                                .id(UUID.randomUUID())
                                .companyId(req.getCompanyId())
                                .documentType(req.getDocumentType())
                                .documentNumber(req.getDocumentNumber())
                                .status("PENDING")
                                .currentStageName("Sales Manager Approval")
                                .build();
                    }
                    return null;
                }
        ));

        AutomationNodeRegistry nodeRegistry = new AutomationNodeRegistry(List.of(
                new TriggerNodeHandler(),
                new SetTransformHandler(evaluator),
                new IfConditionHandler(evaluator),
                new DelayNodeHandler(),
                erpHandler
        ));

        coordinator = new DurableExecutionCoordinator(
                executionRepo, stepRepo, branchRepo, dagCompiler, nodeRegistry, objectMapper
        );
        securityService = new AutomationSecurityService(executionRepo, objectMapper);

        templateService = new SystemAdminAutomationTemplateServiceImpl(workflowRepo, versionRepo, objectMapper);
        templateService.setSsoService(ssoService);

        executionHistoryService = new AutomationExecutionHistoryServiceImpl(
                executionRepo, stepRepo, workflowRepo, versionRepo, auditService
        );
        executionHistoryService.setSecurityService(securityService);

        workflowService = new AutomationWorkflowServiceImpl(workflowRepo, versionRepo, auditService, objectMapper);
        workflowService.setSecurityService(securityService);
        workflowService.setSystemAdminTemplateService(templateService);
        workflowService.setExecutionHistoryService(executionHistoryService);
        workflowService.setExecutionCoordinator(coordinator);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("End-to-End Multi-Tenant QUOTATION_CREATED across Company A and Company B without user JWT")
    void testQuotationCreatedAcrossTwoCompanies() {
        // 1. Sync default templates to both Company A and Company B (and verify idempotency on repeat sync)
        SystemTemplateSyncResultResponse syncResult = templateService.syncAllCompanies();
        assertEquals(2, syncResult.getCompaniesTargeted());
        assertEquals(70, syncResult.getWorkflowsProvisioned());
        int countAfterFirstSync = workflowStore.size();
        SystemTemplateSyncResultResponse repeatSync = templateService.syncAllCompanies(false);
        assertEquals(0, repeatSync.getWorkflowsProvisioned());
        assertEquals(countAfterFirstSync, workflowStore.size());

        // 2. Company A creates high-value quotation (amount = 75000 -> IF true -> Approval Submit)
        PublishDomainEventRequest eventA = PublishDomainEventRequest.builder()
                .eventName("quotation.created")
                .documentType("QUOTATION")
                .documentId(UUID.randomUUID().toString())
                .documentNumber("QT-A-1001")
                .sourceService("account-main")
                .payload(Map.of(
                        "amount", 75000,
                        "discountPct", 5,
                        "customerName", "Alpha Corp",
                        "customerEmail", "alpha@company-a.com",
                        "createdByName", "Alice"
                ))
                .build();

        List<AutomationExecutionResponse> execsA = workflowService.triggerWorkflowsByEvent(
                companyA, eventA, UUID.randomUUID(), "alice"
        );
        assertEquals(1, execsA.size());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsA.get(0).getStatus());
        assertEquals(companyA, execsA.get(0).getCompanyId());

        // Verify approval was submitted strictly for Company A
        assertEquals(1, submittedApprovals.size());
        assertEquals(companyA, submittedApprovals.get(0).getCompanyId());
        assertEquals("QT-A-1001", submittedApprovals.get(0).getDocumentNumber());

        // Verify Set Variables populated quotationNumber in step output
        AutomationStepExecution setVarsStepA = stepStore.values().stream()
                .filter(s -> s.getExecution().getId().equals(execsA.get(0).getId()) && "set_quote_vars".equals(s.getNodeId()))
                .findFirst().orElseThrow();
        assertTrue(setVarsStepA.getOutputPayload().contains("QT-A-1001"));

        // 3. Company B creates low-value quotation (amount = 15000 -> IF false -> Email/Notification only)
        PublishDomainEventRequest eventB = PublishDomainEventRequest.builder()
                .eventName("QUOTATION_CREATED")
                .documentType("QUOTATION")
                .documentId(UUID.randomUUID().toString())
                .documentNumber("QT-B-2001")
                .sourceService("sales-crm")
                .payload(Map.of(
                        "amount", 15000,
                        "discountPct", 2,
                        "customerName", "Beta LLC",
                        "customerEmail", "beta@company-b.com",
                        "createdByName", "Bob"
                ))
                .build();

        List<AutomationExecutionResponse> execsB = workflowService.triggerWorkflowsByEvent(
                companyB, eventB, UUID.randomUUID(), "bob"
        );
        assertEquals(1, execsB.size());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsB.get(0).getStatus());
        assertEquals(companyB, execsB.get(0).getCompanyId());

        // Approval list must still have ONLY Company A's submission
        assertEquals(1, submittedApprovals.size());
        assertTrue(stepStore.values().stream()
                .anyMatch(s -> s.getExecution().getId().equals(execsB.get(0).getId())
                        && "notify_quote_auto".equals(s.getNodeId())
                        && s.getStatus() == AutomationStepStatus.COMPLETED));

        // 4. Company A quotation.approved -> triggers QUOTATION_APPROVED_AUTO_PI
        PublishDomainEventRequest approvedA = PublishDomainEventRequest.builder()
                .eventName("quotation.approved")
                .documentType("QUOTATION")
                .documentId(UUID.randomUUID().toString())
                .documentNumber("QT-A-1001")
                .sourceService("account-main")
                .payload(Map.of(
                        "amount", 60000,
                        "customerName", "Alpha Corp",
                        "customerEmail", "alpha@company-a.com",
                        "createdByName", "Alice"
                ))
                .build();
        List<AutomationExecutionResponse> execsApprovedA = workflowService.triggerWorkflowsByEvent(
                companyA, approvedA, UUID.randomUUID(), "alice"
        );
        assertEquals(1, execsApprovedA.size());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsApprovedA.get(0).getStatus());
        assertEquals(companyA, execsApprovedA.get(0).getCompanyId());
    }

    @Test
    @DisplayName("Legacy ReactFlow-shaped graph (automationNode + data + sourceHandle) compiles & executes")
    void testLegacyReactFlowGraphCompilation() {
        String reactFlowJson = """
                {
                  "nodes": [
                    {
                      "id": "t1",
                      "type": "automationNode",
                      "data": { "nodeType": "trigger:event", "label": "Start", "configuration": { "eventType": "QUOTATION_CREATED" } }
                    },
                    {
                      "id": "s1",
                      "type": "automationNode",
                      "data": { "nodeType": "transform:set", "label": "Vars", "configuration": { "variables": { "doc": "{{ $trigger.documentNumber }}" } } }
                    },
                    {
                      "id": "c1",
                      "type": "automationNode",
                      "data": { "nodeType": "condition:if", "label": "Check", "configuration": { "expression": "$trigger.amount > 1000" } }
                    },
                    {
                      "id": "d1",
                      "type": "automationNode",
                      "data": { "nodeType": "delay", "label": "Wait", "configuration": { "seconds": 0 } }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "t1", "target": "s1", "sourceHandle": "default" },
                    { "id": "e2", "source": "s1", "target": "c1", "sourceHandle": "default" },
                    { "id": "e3", "source": "c1", "target": "d1", "sourceHandle": "true" }
                  ]
                }
                """;

        CompiledDag dag = dagCompiler.compile(reactFlowJson);
        assertEquals("t1", dag.getRootTriggerNode().getId());
        assertEquals("trigger:event", dag.getRootTriggerNode().getNodeType());
        assertEquals("true", dag.getOutgoing("c1").get(0).getSourcePort());
    }

    @Test
    @DisplayName("Sync Companies rolls out template v2 to unmodified Company A while preserving customized Company B")
    void testSyncCompaniesRolloutPreservesCustomizations() {
        templateService.syncAllCompanies();

        AutomationWorkflow tpl = workflowStore.values().stream()
                .filter(w -> w.isSystemTemplate() && SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVAL_FLOW.equals(w.getTemplateKey()))
                .findFirst().orElseThrow();

        // Simulate Company B customizing its clone
        AutomationWorkflow cloneB = workflowStore.values().stream()
                .filter(w -> companyB.equals(w.getCompanyId()) && SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVAL_FLOW.equals(w.getTemplateKey()))
                .findFirst().orElseThrow();
        cloneB.setUpdatedByUsername("companyB-admin");
        cloneB.setDescription("Company B custom flow");

        // Admin updates global template -> v2
        templateService.updateSystemTemplate(
                tpl.getId(),
                SystemAdminTemplateRequest.builder().description("Updated Global Flow v2").build(),
                UUID.randomUUID(),
                "super-admin"
        );

        SystemTemplateSyncResultResponse rollout = templateService.syncAllCompanies(false);
        assertTrue(rollout.getWorkflowsProvisioned() >= 1);

        AutomationWorkflow cloneA = workflowStore.values().stream()
                .filter(w -> companyA.equals(w.getCompanyId()) && SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVAL_FLOW.equals(w.getTemplateKey()))
                .findFirst().orElseThrow();
        assertEquals("Updated Global Flow v2", cloneA.getDescription());
        assertEquals(2, cloneA.getPublishedVersion());

        // Company B's custom edit must remain intact when overwriteExisting=false
        assertEquals("Company B custom flow", cloneB.getDescription());
    }

    @Test
    @DisplayName("Enforces cross-tenant isolation and recovers stalled RUNNING executions across all companies")
    void testCrossTenantIsolationAndStalledRecovery() {
        CurrentUserContext.setCompanyId(companyA);
        assertThrows(AccessDeniedException.class, () -> securityService.enforceTenantAccess(companyB));
        CurrentUserContext.clear();

        AutomationWorkflow wfA = AutomationWorkflow.builder().id(UUID.randomUUID()).companyId(companyA).name("WF-A").build();
        AutomationWorkflow wfB = AutomationWorkflow.builder().id(UUID.randomUUID()).companyId(companyB).name("WF-B").build();

        AutomationExecution stalledA = AutomationExecution.builder()
                .id(UUID.randomUUID()).companyId(companyA).workflow(wfA).versionNumber(1)
                .status(AutomationExecutionStatus.RUNNING).startedAt(LocalDateTime.now().minusMinutes(15)).build();
        AutomationExecution stalledB = AutomationExecution.builder()
                .id(UUID.randomUUID()).companyId(companyB).workflow(wfB).versionNumber(1)
                .status(AutomationExecutionStatus.RUNNING).startedAt(LocalDateTime.now().minusMinutes(15)).build();
        executionStore.put(stalledA.getId(), stalledA);
        executionStore.put(stalledB.getId(), stalledB);

        AutomationRecoveryService recoveryService = new AutomationRecoveryService(executionRepo, coordinator);
        int recovered = recoveryService.recoverStalledExecutions(300);

        assertEquals(2, recovered);
        assertEquals(AutomationExecutionStatus.TIMED_OUT, stalledA.getStatus());
        assertEquals(AutomationExecutionStatus.TIMED_OUT, stalledB.getStatus());
    }

    @Test
    @DisplayName("Executes Purchase Order threshold approval per company without cross-tenant leakage")
    void testPurchaseOrderMultiTenantWorkflowExecution() {
        workflowService.setSystemAdminTemplateService(null);
        provisionThresholdApprovalWorkflow(
                companyA,
                "Company A PO Approval",
                "PURCHASE_ORDER_CREATED",
                "$trigger.amount > 50000",
                "PURCHASE",
                "PURCHASE_ORDER"
        );
        provisionThresholdApprovalWorkflow(
                companyB,
                "Company B PO Approval",
                "PURCHASE_ORDER_CREATED",
                "$trigger.amount > 50000",
                "PURCHASE",
                "PURCHASE_ORDER"
        );

        UUID poAId = UUID.randomUUID();
        PublishDomainEventRequest eventA = new PublishDomainEventRequest();
        eventA.setEventName("purchase_order.created");
        eventA.setDocumentType("PURCHASE_ORDER");
        eventA.setDocumentId(poAId.toString());
        eventA.setDocumentNumber("PO-A-001");
        eventA.setPayload(Map.of(
                "companyId", companyA.toString(),
                "amount", 75000,
                "totalAmount", 75000,
                "documentNumber", "PO-A-001",
                "status", "DRAFT"
        ));

        List<AutomationExecutionResponse> execsA = workflowService.triggerWorkflowsByEvent(
                companyA, eventA, UUID.randomUUID(), "alice"
        );
        assertEquals(1, execsA.size());
        assertEquals(companyA, execsA.get(0).getCompanyId());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsA.get(0).getStatus());

        assertEquals(1, submittedApprovals.size());
        assertEquals(companyA, submittedApprovals.get(0).getCompanyId());
        assertEquals("PURCHASE", submittedApprovals.get(0).getModuleName());
        assertEquals("PURCHASE_ORDER", submittedApprovals.get(0).getDocumentType());
        assertEquals(poAId, submittedApprovals.get(0).getDocumentId());

        // Company B PO below threshold (15000 <= 50000 -> FALSE branch, no approval submitted)
        UUID poBId = UUID.randomUUID();
        PublishDomainEventRequest eventB = new PublishDomainEventRequest();
        eventB.setEventName("purchase_order.created");
        eventB.setDocumentType("PURCHASE_ORDER");
        eventB.setDocumentId(poBId.toString());
        eventB.setDocumentNumber("PO-B-002");
        eventB.setPayload(Map.of(
                "companyId", companyB.toString(),
                "amount", 15000,
                "totalAmount", 15000,
                "documentNumber", "PO-B-002",
                "status", "DRAFT"
        ));
        List<AutomationExecutionResponse> execsB = workflowService.triggerWorkflowsByEvent(
                companyB, eventB, UUID.randomUUID(), "bob"
        );
        assertEquals(1, execsB.size());
        assertEquals(companyB, execsB.get(0).getCompanyId());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsB.get(0).getStatus());
        assertEquals(1, submittedApprovals.size());
    }

    @Test
    @DisplayName("Executes Expense Request threshold approval per company without cross-tenant leakage")
    void testExpenseRequestMultiTenantWorkflowExecution() {
        provisionThresholdApprovalWorkflow(
                companyA,
                "Company A Expense Approval",
                "EXPENSE_REQUEST_SUBMITTED",
                "$trigger.amount > 10000",
                "EXPENSES",
                "EXPENSE_REQUEST"
        );
        provisionThresholdApprovalWorkflow(
                companyB,
                "Company B Expense Approval",
                "EXPENSE_REQUEST_SUBMITTED",
                "$trigger.amount > 10000",
                "EXPENSES",
                "EXPENSE_REQUEST"
        );

        UUID expAId = UUID.randomUUID();
        PublishDomainEventRequest eventA = new PublishDomainEventRequest();
        eventA.setEventName("expense_request.submitted");
        eventA.setDocumentType("EXPENSE_REQUEST");
        eventA.setDocumentId(expAId.toString());
        eventA.setDocumentNumber("EXP-A-101");
        eventA.setPayload(Map.of(
                "companyId", companyA.toString(),
                "amount", 25000,
                "totalAmount", 25000,
                "documentNumber", "EXP-A-101",
                "status", "SUBMITTED"
        ));

        List<AutomationExecutionResponse> execsA = workflowService.triggerWorkflowsByEvent(
                companyA, eventA, UUID.randomUUID(), "alice"
        );
        assertEquals(1, execsA.size());
        assertEquals(companyA, execsA.get(0).getCompanyId());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsA.get(0).getStatus());

        assertEquals(1, submittedApprovals.size());
        assertEquals(companyA, submittedApprovals.get(0).getCompanyId());
        assertEquals("EXPENSES", submittedApprovals.get(0).getModuleName());
        assertEquals("EXPENSE_REQUEST", submittedApprovals.get(0).getDocumentType());
        assertEquals(expAId, submittedApprovals.get(0).getDocumentId());

        // Company B Expense below threshold (2000 <= 10000 -> FALSE branch, no approval submitted)
        UUID expBId = UUID.randomUUID();
        PublishDomainEventRequest eventB = new PublishDomainEventRequest();
        eventB.setEventName("expense_request.submitted");
        eventB.setDocumentType("EXPENSE_REQUEST");
        eventB.setDocumentId(expBId.toString());
        eventB.setDocumentNumber("EXP-B-102");
        eventB.setPayload(Map.of(
                "companyId", companyB.toString(),
                "amount", 2000,
                "totalAmount", 2000,
                "documentNumber", "EXP-B-102",
                "status", "SUBMITTED"
        ));

        List<AutomationExecutionResponse> execsB = workflowService.triggerWorkflowsByEvent(
                companyB, eventB, UUID.randomUUID(), "bob"
        );
        assertEquals(1, execsB.size());
        assertEquals(companyB, execsB.get(0).getCompanyId());
        assertEquals(AutomationExecutionStatus.COMPLETED, execsB.get(0).getStatus());
        assertEquals(1, submittedApprovals.size());
    }

    private void provisionThresholdApprovalWorkflow(
            UUID companyId,
            String name,
            String eventType,
            String conditionExpr,
            String moduleName,
            String documentType
    ) {
        UUID wfId = UUID.randomUUID();
        String graphJson = """
                {
                  "nodes": [
                    { "id": "t1", "nodeType": "trigger:event", "configuration": { "eventType": "%s" } },
                    { "id": "c1", "nodeType": "condition:if", "configuration": { "expression": "%s" } },
                    { "id": "a1", "nodeType": "erp:approval:submit", "configuration": { "moduleName": "%s", "documentType": "%s", "documentId": "{{ $trigger.documentId }}", "documentNumber": "{{ $trigger.documentNumber }}", "amount": "{{ $trigger.amount }}" } }
                  ],
                  "edges": [
                    { "id": "e1", "source": "t1", "target": "c1", "sourcePort": "default" },
                    { "id": "e2", "source": "c1", "target": "a1", "sourcePort": "true" }
                  ]
                }
                """.formatted(eventType, conditionExpr, moduleName, documentType);

        AutomationWorkflow wf = AutomationWorkflow.builder()
                .id(wfId)
                .companyId(companyId)
                .name(name)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .triggerConfig("{\"eventName\":\"" + eventType + "\"}")
                .draftGraph(graphJson)
                .status(AutomationWorkflowStatus.ACTIVE)
                .publishedVersion(1)
                .build();
        wf.setIsDeleted(false);
        workflowStore.put(wfId, wf);

        AutomationWorkflowVersion version = AutomationWorkflowVersion.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(wf)
                .versionNumber(1)
                .publishedGraph(graphJson)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .triggerConfig("{\"eventName\":\"" + eventType + "\"}")
                .build();
        versionStore.put(version.getId(), version);
    }

    private AutomationWorkflowRepository createWorkflowRepoProxy() {
        return (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationWorkflow w = (AutomationWorkflow) args[0];
                        if (w.getId() == null) w.setId(UUID.randomUUID());
                        workflowStore.put(w.getId(), w);
                        return w;
                    }
                    if ("findByIdAndCompanyIdAndIsDeletedFalse".equals(m)) {
                        UUID id = (UUID) args[0], cId = (UUID) args[1];
                        AutomationWorkflow w = workflowStore.get(id);
                        return (w != null && cId.equals(w.getCompanyId()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                ? Optional.of(w) : Optional.empty();
                    }
                    if ("findByCompanyIdAndStatusAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        AutomationWorkflowStatus st = (AutomationWorkflowStatus) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> cId.equals(w.getCompanyId()) && w.getStatus() == st && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        AutomationWorkflowStatus st = (AutomationWorkflowStatus) args[0];
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && w.getStatus() == st && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIdAndIsSystemTemplateTrueAndIsDeletedFalse".equals(m)) {
                        UUID id = (UUID) args[0];
                        AutomationWorkflow w = workflowStore.get(id);
                        return (w != null && w.isSystemTemplate() && !Boolean.TRUE.equals(w.getIsDeleted()))
                                ? Optional.of(w) : Optional.empty();
                    }
                    if ("existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse".equals(m)) {
                        String k = (String) args[0];
                        return workflowStore.values().stream()
                                .anyMatch(w -> w.isSystemTemplate() && k.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String k = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && k.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndSourceTemplateIdAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0], sId = (UUID) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && sId.equals(w.getSourceTemplateId()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String k = (String) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && k.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .findFirst();
                    }
                    if ("findFirstByCompanyIdAndSourceTemplateIdAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0], sId = (UUID) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && sId.equals(w.getSourceTemplateId()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .findFirst();
                    }
                    if ("existsByCompanyIdAndNameAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String n = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && n.equalsIgnoreCase(w.getName()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("findDistinctCompanyIds".equals(m)) {
                        return workflowStore.values().stream().map(AutomationWorkflow::getCompanyId).filter(Objects::nonNull).distinct().toList();
                    }
                    return null;
                }
        );
    }

    private AutomationWorkflowVersionRepository createVersionRepoProxy() {
        return (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationWorkflowVersion v = (AutomationWorkflowVersion) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        versionStore.put(v.getId(), v);
                        return v;
                    }
                    if ("findByWorkflow_IdAndVersionNumberAndCompanyId".equals(m)) {
                        UUID wfId = (UUID) args[0];
                        Integer ver = (Integer) args[1];
                        UUID cId = (UUID) args[2];
                        return versionStore.values().stream()
                                .filter(v -> wfId.equals(v.getWorkflow().getId()) && ver.equals(v.getVersionNumber()) && cId.equals(v.getCompanyId()))
                                .findFirst();
                    }
                    return Optional.empty();
                }
        );
    }

    private AutomationExecutionRepository createExecutionRepoProxy() {
        return (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationExecution e = (AutomationExecution) args[0];
                        if (e.getId() == null) e.setId(UUID.randomUUID());
                        executionStore.put(e.getId(), e);
                        return e;
                    }
                    if ("findByIdAndCompanyId".equals(m)) {
                        UUID id = (UUID) args[0], cId = (UUID) args[1];
                        AutomationExecution e = executionStore.get(id);
                        return (e != null && cId.equals(e.getCompanyId())) ? Optional.of(e) : Optional.empty();
                    }
                    if ("findByCompanyIdAndIdempotencyKey".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String key = (String) args[1];
                        return executionStore.values().stream()
                                .filter(e -> cId.equals(e.getCompanyId()) && key.equals(e.getIdempotencyKey()))
                                .findFirst();
                    }
                    if ("searchExecutions".equals(m)) {
                        UUID cId = (UUID) args[0];
                        UUID wfId = (UUID) args[1];
                        AutomationExecutionStatus st = (AutomationExecutionStatus) args[2];
                        List<AutomationExecution> list = executionStore.values().stream()
                                .filter(e -> (cId == null || cId.equals(e.getCompanyId()))
                                        && (wfId == null || (e.getWorkflow() != null && wfId.equals(e.getWorkflow().getId())))
                                        && (st == null || st == e.getStatus()))
                                .toList();
                        return new PageImpl<>(list);
                    }
                    return null;
                }
        );
    }

    private AutomationStepExecutionRepository createStepRepoProxy() {
        return (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationStepExecution s = (AutomationStepExecution) args[0];
                        if (s.getId() == null) s.setId(UUID.randomUUID());
                        stepStore.put(s.getId(), s);
                        return s;
                    }
                    if ("findByExecution_IdAndNodeIdAndCompanyId".equals(m)) {
                        UUID execId = (UUID) args[0];
                        String nodeId = (String) args[1];
                        UUID cId = (UUID) args[2];
                        return stepStore.values().stream()
                                .filter(s -> execId.equals(s.getExecution().getId()) && nodeId.equals(s.getNodeId()) && cId.equals(s.getCompanyId()))
                                .findFirst();
                    }
                    return null;
                }
        );
    }
}
