package com.erp.workflow.automation.engine.runtime;

import com.erp.workflow.automation.compiler.DagCompiler;
import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.handlers.DelayNodeHandler;
import com.erp.workflow.automation.engine.node.handlers.IfConditionHandler;
import com.erp.workflow.automation.engine.node.handlers.SetTransformHandler;
import com.erp.workflow.automation.engine.node.handlers.TriggerNodeHandler;
import com.erp.workflow.automation.entity.AutomationBranchCoordination;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.enums.BranchCoordinationStatus;
import com.erp.workflow.automation.repository.AutomationBranchCoordinationRepository;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DurableExecutionCoordinatorTest {

    private AutomationExecutionRepository executionRepository;
    private AutomationStepExecutionRepository stepExecutionRepository;
    private AutomationBranchCoordinationRepository branchCoordinationRepository;

    private Map<UUID, AutomationExecution> executionStore;
    private Map<String, AutomationStepExecution> stepExecutionStore;
    private Map<String, AutomationBranchCoordination> branchStore;

    private DagCompiler dagCompiler;
    private AutomationNodeRegistry nodeRegistry;
    private ObjectMapper objectMapper;
    private DurableExecutionCoordinator coordinator;
    private AutomationRecoveryService recoveryService;

    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        executionStore = new HashMap<>();
        stepExecutionStore = new HashMap<>();
        branchStore = new HashMap<>();
        objectMapper = new ObjectMapper();

        dagCompiler = new DagCompiler(objectMapper);
        RestrictedExpressionEvaluator expressionEvaluator = new RestrictedExpressionEvaluator();

        nodeRegistry = new AutomationNodeRegistry(List.of(
                new TriggerNodeHandler(),
                new IfConditionHandler(expressionEvaluator),
                new SetTransformHandler(expressionEvaluator),
                new DelayNodeHandler()
        ));

        // Proxy Execution Repository
        executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationExecution ex = (AutomationExecution) args[0];
                        if (ex.getId() == null) {
                            ex.setId(UUID.randomUUID());
                        }
                        executionStore.put(ex.getId(), ex);
                        return ex;
                    } else if ("findByIdAndCompanyId".equals(name)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationExecution ex = executionStore.get(id);
                        if (ex != null && cId.equals(ex.getCompanyId())) {
                            return Optional.of(ex);
                        }
                        return Optional.empty();
                    } else if ("searchExecutions".equals(name)) {
                        AutomationExecutionStatus statusFilter = (AutomationExecutionStatus) args[2];
                        List<AutomationExecution> matched = executionStore.values().stream()
                                .filter(e -> statusFilter == null || e.getStatus() == statusFilter)
                                .toList();
                        return new PageImpl<>(matched);
                    }
                    return null;
                }
        );

        // Proxy Step Execution Repository
        stepExecutionRepository = (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationStepExecution step = (AutomationStepExecution) args[0];
                        if (step.getId() == null) {
                            step.setId(UUID.randomUUID());
                        }
                        String key = step.getExecution().getId() + ":" + step.getNodeId();
                        stepExecutionStore.put(key, step);
                        return step;
                    } else if ("findByExecution_IdAndNodeIdAndCompanyId".equals(name)) {
                        UUID exId = (UUID) args[0];
                        String nodeId = (String) args[1];
                        UUID cId = (UUID) args[2];
                        String key = exId + ":" + nodeId;
                        AutomationStepExecution s = stepExecutionStore.get(key);
                        if (s != null && cId.equals(s.getCompanyId())) {
                            return Optional.of(s);
                        }
                        return Optional.empty();
                    }
                    return null;
                }
        );

        // Proxy Branch Coordination Repository
        branchCoordinationRepository = (AutomationBranchCoordinationRepository) Proxy.newProxyInstance(
                AutomationBranchCoordinationRepository.class.getClassLoader(),
                new Class<?>[]{AutomationBranchCoordinationRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("save".equals(name)) {
                        AutomationBranchCoordination b = (AutomationBranchCoordination) args[0];
                        if (b.getId() == null) {
                            b.setId(UUID.randomUUID());
                        }
                        String key = b.getExecution().getId() + ":" + b.getJoinNodeId();
                        branchStore.put(key, b);
                        return b;
                    } else if ("findByExecution_IdAndJoinNodeIdAndCompanyId".equals(name)) {
                        UUID exId = (UUID) args[0];
                        String joinNodeId = (String) args[1];
                        UUID cId = (UUID) args[2];
                        String key = exId + ":" + joinNodeId;
                        AutomationBranchCoordination b = branchStore.get(key);
                        if (b != null && cId.equals(b.getCompanyId())) {
                            return Optional.of(b);
                        }
                        return Optional.empty();
                    }
                    return null;
                }
        );

        coordinator = new DurableExecutionCoordinator(
                executionRepository,
                stepExecutionRepository,
                branchCoordinationRepository,
                dagCompiler,
                nodeRegistry,
                objectMapper
        );

        recoveryService = new AutomationRecoveryService(executionRepository, coordinator);
    }

    @Test
    @DisplayName("Should execute a linear DAG to completion and persist step executions")
    void testExecuteLinearWorkflow() {
        String graphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "On Order Created" },
                {
                    "id": "s1",
                    "type": "transform:set",
                    "label": "Format Greeting",
                    "configuration": {
                        "values": {
                            "greeting": "Hello Order",
                            "orderId": "{{ $trigger.orderId }}"
                        }
                    }
                }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "s1" }
            ]
        }
        """;

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Order Greeter")
                .draftGraph(graphJson)
                .build();

        AutomationExecution execution = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.QUEUED)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.ERP_EVENT)
                .idempotencyKey(UUID.randomUUID().toString())
                .triggerPayload("{\"orderId\": \"ORD-9988\"}")
                .contextData("{}")
                .build();

        executionStore.put(execution.getId(), execution);

        AutomationExecution result = coordinator.executeRun(execution.getId(), companyId);

        assertEquals(AutomationExecutionStatus.COMPLETED, result.getStatus());
        assertNotNull(result.getStartedAt());
        assertNotNull(result.getCompletedAt());

        // Verify Step Executions
        String t1Key = execution.getId() + ":t1";
        String s1Key = execution.getId() + ":s1";
        assertTrue(stepExecutionStore.containsKey(t1Key));
        assertTrue(stepExecutionStore.containsKey(s1Key));
        assertEquals(AutomationStepStatus.COMPLETED, stepExecutionStore.get(t1Key).getStatus());
        assertEquals(AutomationStepStatus.COMPLETED, stepExecutionStore.get(s1Key).getStatus());
        assertTrue(stepExecutionStore.get(s1Key).getOutputPayload().contains("Hello Order"));
        assertTrue(stepExecutionStore.get(s1Key).getOutputPayload().contains("ORD-9988"));
    }

    @Test
    @DisplayName("Should execute conditional branching (following only matching true branch)")
    void testConditionalBranchingTrueBranch() {
        String graphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "Order Trigger" },
                {
                    "id": "cond1",
                    "type": "condition:if",
                    "label": "Is High Value?",
                    "configuration": {
                        "expression": "$trigger.amount > 50000"
                    }
                },
                {
                    "id": "step_true",
                    "type": "transform:set",
                    "label": "Manager Review Required",
                    "configuration": { "values": { "requiresApproval": true } }
                },
                {
                    "id": "step_false",
                    "type": "transform:set",
                    "label": "Auto Approve",
                    "configuration": { "values": { "requiresApproval": false } }
                }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "cond1" },
                { "id": "e2", "source": "cond1", "target": "step_true", "sourcePort": "true" },
                { "id": "e3", "source": "cond1", "target": "step_false", "sourcePort": "false" }
            ]
        }
        """;

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Approval Router")
                .draftGraph(graphJson)
                .build();

        // High value order (amount = 75000 > 50000) -> condition evaluates true
        AutomationExecution execution = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.QUEUED)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.ERP_EVENT)
                .idempotencyKey(UUID.randomUUID().toString())
                .triggerPayload("{\"amount\": 75000}")
                .contextData("{}")
                .build();

        executionStore.put(execution.getId(), execution);

        AutomationExecution result = coordinator.executeRun(execution.getId(), companyId);

        assertEquals(AutomationExecutionStatus.COMPLETED, result.getStatus());
        assertTrue(stepExecutionStore.containsKey(execution.getId() + ":step_true"), "step_true must execute");
        assertFalse(stepExecutionStore.containsKey(execution.getId() + ":step_false"), "step_false must NOT execute for true branch");
    }

    @Test
    @DisplayName("Should coordinate fan-in join gate waiting for all parallel parents to complete")
    void testFanInJoinGateExecution() {
        String graphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "Start" },
                { "id": "branchA", "type": "transform:set", "configuration": { "values": { "a": 1 } } },
                { "id": "branchB", "type": "transform:set", "configuration": { "values": { "b": 2 } } },
                { "id": "joinGate", "type": "transform:set", "configuration": { "values": { "joined": true } } }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "branchA" },
                { "id": "e2", "source": "t1", "target": "branchB" },
                { "id": "e3", "source": "branchA", "target": "joinGate" },
                { "id": "e4", "source": "branchB", "target": "joinGate" }
            ]
        }
        """;

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Parallel Join Workflow")
                .draftGraph(graphJson)
                .build();

        AutomationExecution execution = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.QUEUED)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.ERP_EVENT)
                .idempotencyKey(UUID.randomUUID().toString())
                .triggerPayload("{}")
                .contextData("{}")
                .build();

        executionStore.put(execution.getId(), execution);

        AutomationExecution result = coordinator.executeRun(execution.getId(), companyId);

        assertEquals(AutomationExecutionStatus.COMPLETED, result.getStatus());

        // Join gate should have executed and succeeded
        assertTrue(stepExecutionStore.containsKey(execution.getId() + ":joinGate"));
        assertEquals(AutomationStepStatus.COMPLETED, stepExecutionStore.get(execution.getId() + ":joinGate").getStatus());

        // Coordination entity in DB should be marked SATISFIED
        String coordKey = execution.getId() + ":joinGate";
        assertTrue(branchStore.containsKey(coordKey));
        AutomationBranchCoordination coord = branchStore.get(coordKey);
        assertEquals(2, coord.getExpectedBranches());
        assertEquals(2, coord.getCompletedBranches());
        assertEquals(BranchCoordinationStatus.SATISFIED, coord.getStatus());
    }

    @Test
    @DisplayName("Should guarantee node idempotency by skipping steps already COMPLETED in DB")
    void testNodeIdempotencySkipsCompletedSteps() {
        String graphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "Start" },
                { "id": "s1", "type": "transform:set", "configuration": { "values": { "initial": "persisted" } } }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "s1" }
            ]
        }
        """;

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Idempotent Workflow")
                .draftGraph(graphJson)
                .build();

        AutomationExecution execution = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .status(AutomationExecutionStatus.RUNNING)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.ERP_EVENT)
                .idempotencyKey(UUID.randomUUID().toString())
                .triggerPayload("{}")
                .contextData("{}")
                .build();

        executionStore.put(execution.getId(), execution);

        // Pre-persist s1 step as COMPLETED with special output
        AutomationStepExecution preExistingStep = AutomationStepExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .execution(execution)
                .nodeId("s1")
                .nodeType("transform:set")
                .nodeName("s1")
                .status(AutomationStepStatus.COMPLETED)
                .outputPayload("{\"specialKey\": \"cachedResult\"}")
                .retryCount(0)
                .build();

        stepExecutionStore.put(execution.getId() + ":s1", preExistingStep);

        AutomationExecution result = coordinator.executeRun(execution.getId(), companyId);

        assertEquals(AutomationExecutionStatus.COMPLETED, result.getStatus());
        // Verify preExistingStep was not overwritten
        assertEquals("{\"specialKey\": \"cachedResult\"}", stepExecutionStore.get(execution.getId() + ":s1").getOutputPayload());
    }

    @Test
    @DisplayName("Should pin published version snapshot and ignore subsequent draft edits")
    void testVersionPinningExecutesVersionSnapshot() {
        String versionGraphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "Trigger" },
                { "id": "v1_step", "type": "transform:set", "configuration": { "values": { "version": "v1" } } }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "v1_step" }
            ]
        }
        """;

        String mutatedDraftGraphJson = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "type": "trigger", "label": "Trigger" },
                { "id": "draft_step", "type": "transform:set", "configuration": { "values": { "version": "draft" } } }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "draft_step" }
            ]
        }
        """;

        AutomationWorkflow workflow = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .name("Versioned Workflow")
                .draftGraph(mutatedDraftGraphJson) // Draft has draft_step
                .build();

        AutomationWorkflowVersion version1 = AutomationWorkflowVersion.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .versionNumber(1)
                .publishedGraph(versionGraphJson) // Pinned version has v1_step
                .build();

        AutomationExecution execution = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflow(workflow)
                .workflowVersion(version1) // Pinned to Version 1!
                .status(AutomationExecutionStatus.QUEUED)
                .versionNumber(1)
                .triggerSource(AutomationTriggerSource.ERP_EVENT)
                .idempotencyKey(UUID.randomUUID().toString())
                .triggerPayload("{}")
                .contextData("{}")
                .build();

        executionStore.put(execution.getId(), execution);

        AutomationExecution result = coordinator.executeRun(execution.getId(), companyId);

        assertEquals(AutomationExecutionStatus.COMPLETED, result.getStatus());
        assertTrue(stepExecutionStore.containsKey(execution.getId() + ":v1_step"), "Must execute node from pinned version");
        assertFalse(stepExecutionStore.containsKey(execution.getId() + ":draft_step"), "Must NOT execute node from mutated draft");
    }

    @Test
    @DisplayName("Should detect stalled execution and transition to TIMED_OUT via RecoveryService")
    void testRecoveryServiceDetectsTimeout() {
        AutomationExecution stalled = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .status(AutomationExecutionStatus.RUNNING)
                .startedAt(LocalDateTime.now().minusMinutes(30))
                .build();

        executionStore.put(stalled.getId(), stalled);

        int handled = recoveryService.recoverStalledExecutions(600); // 10 minutes timeout threshold

        assertEquals(1, handled);
        assertEquals(AutomationExecutionStatus.TIMED_OUT, stalled.getStatus());
        assertNotNull(stalled.getErrorMessage());
        assertTrue(stalled.getErrorMessage().contains("timed out after exceeding threshold"));
    }
}
