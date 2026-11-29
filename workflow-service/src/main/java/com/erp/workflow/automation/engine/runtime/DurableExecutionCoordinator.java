package com.erp.workflow.automation.engine.runtime;

import com.erp.workflow.automation.compiler.DagCompiler;
import com.erp.workflow.automation.compiler.model.CompiledDag;
import com.erp.workflow.automation.compiler.model.GraphEdgeDefinition;
import com.erp.workflow.automation.compiler.model.GraphNodeDefinition;
import com.erp.workflow.automation.compiler.model.WorkflowSettings;
import com.erp.workflow.automation.debugger.AutomationExecutionBroadcaster;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.automation.entity.AutomationBranchCoordination;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationStepExecution;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.enums.BranchCoordinationStatus;
import com.erp.workflow.automation.repository.AutomationBranchCoordinationRepository;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class DurableExecutionCoordinator {

    private final AutomationExecutionRepository executionRepository;
    private final AutomationStepExecutionRepository stepExecutionRepository;
    private final AutomationBranchCoordinationRepository branchCoordinationRepository;
    private final DagCompiler dagCompiler;
    private final AutomationNodeRegistry nodeRegistry;
    private final ObjectMapper objectMapper;
    private final AutomationExecutionBroadcaster broadcaster;

    @Autowired
    public DurableExecutionCoordinator(
            AutomationExecutionRepository executionRepository,
            AutomationStepExecutionRepository stepExecutionRepository,
            AutomationBranchCoordinationRepository branchCoordinationRepository,
            DagCompiler dagCompiler,
            AutomationNodeRegistry nodeRegistry,
            ObjectMapper objectMapper,
            AutomationExecutionBroadcaster broadcaster) {
        this.executionRepository = executionRepository;
        this.stepExecutionRepository = stepExecutionRepository;
        this.branchCoordinationRepository = branchCoordinationRepository;
        this.dagCompiler = dagCompiler;
        this.nodeRegistry = nodeRegistry;
        this.objectMapper = objectMapper;
        this.broadcaster = broadcaster;
    }

    public DurableExecutionCoordinator(
            AutomationExecutionRepository executionRepository,
            AutomationStepExecutionRepository stepExecutionRepository,
            AutomationBranchCoordinationRepository branchCoordinationRepository,
            DagCompiler dagCompiler,
            AutomationNodeRegistry nodeRegistry,
            ObjectMapper objectMapper) {
        this(executionRepository, stepExecutionRepository, branchCoordinationRepository, dagCompiler, nodeRegistry, objectMapper, null);
    }

    /**
     * Executes an entire workflow run synchronously or step-by-step with guaranteed DB durability.
     * Pins the exact workflow version snapshot and resolves parallel branches and join gates.
     *
     * @param executionId Primary key of the AutomationExecution
     * @param companyId Tenant company identifier
     * @return Final updated execution entity
     */
    @Transactional
    public AutomationExecution executeRun(UUID executionId, UUID companyId) {
        AutomationExecution execution = executionRepository.findByIdAndCompanyId(executionId, companyId)
                .orElseThrow(() -> new WorkflowValidationException("Execution not found: " + executionId));

        if (execution.getStatus() == AutomationExecutionStatus.COMPLETED ||
            execution.getStatus() == AutomationExecutionStatus.CANCELLED ||
            execution.getStatus() == AutomationExecutionStatus.FAILED) {
            log.info("Execution {} is already in terminal status {}, skipping.", executionId, execution.getStatus());
            return execution;
        }

        // 1. Version Pinning: Extract graph strictly from pinned version or draft snapshot
        String graphJson = resolvePinnedGraph(execution);
        CompiledDag dag = dagCompiler.compile(graphJson);
        WorkflowSettings settings = dag.getGraphDefinition().getSettings() != null
                ? dag.getGraphDefinition().getSettings()
                : new WorkflowSettings();

        // 2. Transition State: QUEUED -> RUNNING
        execution.setStatus(AutomationExecutionStatus.RUNNING);
        execution.setStartedAt(LocalDateTime.now());
        execution = executionRepository.save(execution);

        if (broadcaster != null && execution.getWorkflow() != null) {
            broadcaster.broadcastExecutionStarted(companyId, execution.getWorkflow().getId(), execution.getId(),
                    execution.getVersionNumber(), execution.getTriggerSource() != null ? execution.getTriggerSource().name() : null);
        }

        Map<String, Object> globalContext = parseContextData(execution.getContextData());
        Map<String, Object> triggerData = parseContextData(execution.getTriggerPayload());
        globalContext.put("$trigger", triggerData);
        globalContext.put("trigger", triggerData);

        // 3. Execution Queue: Start with Root Trigger Node
        Queue<String> readyNodes = new LinkedList<>();
        readyNodes.add(dag.getRootTriggerNode().getId());

        Set<String> executedInThisRun = new HashSet<>();

        while (!readyNodes.isEmpty()) {
            String currentNodeId = readyNodes.poll();
            GraphNodeDefinition node = dag.getNode(currentNodeId);

            if (node == null) {
                log.warn("Node {} does not exist in compiled DAG, skipping.", currentNodeId);
                continue;
            }

            // 4. Check Node Idempotency & Avoid Duplicate Step Invocations
            Optional<AutomationStepExecution> existingStep = stepExecutionRepository
                    .findByExecution_IdAndNodeIdAndCompanyId(executionId, currentNodeId, companyId);

            if (existingStep.isPresent() && existingStep.get().getStatus() == AutomationStepStatus.COMPLETED) {
                log.info("Node {} already completed in execution {}, reusing result (Idempotent).", currentNodeId, executionId);
                // Load existing output into context
                Map<String, Object> existingOut = parseContextData(existingStep.get().getOutputPayload());
                globalContext.put(currentNodeId, existingOut);
                continue;
            }

            // 5. Execute Node via Registered Handler
            NodeExecutionOutput output = executeSingleNode(execution, node, globalContext, companyId, settings);

            if (output.getStatus() == AutomationStepStatus.FAILED) {
                if ("STOP_ON_ERROR".equalsIgnoreCase(settings.getErrorHandlingPolicy())) {
                    execution.setStatus(AutomationExecutionStatus.FAILED);
                    execution.setErrorMessage("Execution failed at node '" + node.getId() + "': " + output.getErrorMessage());
                    execution.setCompletedAt(LocalDateTime.now());
                    execution.setDurationMs(Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
                    execution.setContextData(serializeContext(globalContext));
                    if (broadcaster != null && execution.getWorkflow() != null) {
                        broadcaster.broadcastExecutionFailed(companyId, execution.getWorkflow().getId(), execution.getId(),
                                execution.getDurationMs(), execution.getErrorMessage());
                    }
                    return executionRepository.save(execution);
                }
            }

            // Record output in global context map
            globalContext.put(currentNodeId, output.getOutputData());
            executedInThisRun.add(currentNodeId);

            // 6. Branch Scheduling & Fan-In Join Coordination
            List<GraphEdgeDefinition> outgoing = dag.getOutgoing(currentNodeId);
            String selectedBranch = output.getSelectedBranch();
            if (broadcaster != null && execution.getWorkflow() != null && StringUtils.hasText(selectedBranch)) {
                broadcaster.broadcastBranchEvaluated(companyId, execution.getWorkflow().getId(), execution.getId(),
                        currentNodeId, selectedBranch);
            }

            for (GraphEdgeDefinition edge : outgoing) {
                // If edge specifies a port/branch (e.g. 'true' or 'false'), verify match
                if (StringUtils.hasText(edge.getSourcePort()) && !"default".equalsIgnoreCase(edge.getSourcePort())) {
                    if (!edge.getSourcePort().equalsIgnoreCase(selectedBranch)) {
                        log.debug("Skipping inactive edge branch '{}' from node {}", edge.getSourcePort(), currentNodeId);
                        continue;
                    }
                }

                String targetNodeId = edge.getTarget();

                // Fan-In Check: Is target a Join Node with multiple incoming branches?
                if (dag.isJoinNode(targetNodeId)) {
                    boolean joinSatisfied = coordinateJoin(execution, targetNodeId, currentNodeId, dag, companyId, output.getOutputData());
                    if (joinSatisfied) {
                        readyNodes.add(targetNodeId);
                    }
                } else {
                    // Standard single-input node
                    if (!executedInThisRun.contains(targetNodeId)) {
                        readyNodes.add(targetNodeId);
                    }
                }
            }
        }

        // 7. Transition to COMPLETED
        execution.setStatus(AutomationExecutionStatus.COMPLETED);
        execution.setCompletedAt(LocalDateTime.now());
        execution.setDurationMs(Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis());
        execution.setContextData(serializeContext(globalContext));

        if (broadcaster != null && execution.getWorkflow() != null) {
            broadcaster.broadcastExecutionCompleted(companyId, execution.getWorkflow().getId(), execution.getId(),
                    execution.getDurationMs());
        }

        return executionRepository.save(execution);
    }

    private NodeExecutionOutput executeSingleNode(AutomationExecution execution,
                                                  GraphNodeDefinition node,
                                                  Map<String, Object> globalContext,
                                                  UUID companyId,
                                                  WorkflowSettings settings) {
        LocalDateTime startedAt = LocalDateTime.now();

        AutomationStepExecution step = stepExecutionRepository
                .findByExecution_IdAndNodeIdAndCompanyId(execution.getId(), node.getId(), companyId)
                .orElseGet(() -> AutomationStepExecution.builder()
                        .companyId(companyId)
                        .execution(execution)
                        .nodeId(node.getId())
                        .nodeType(node.getNodeType())
                        .nodeName(StringUtils.hasText(node.getLabel()) ? node.getLabel() : node.getId())
                        .retryCount(0)
                        .build());

        step.setStatus(AutomationStepStatus.RUNNING);
        step.setStartedAt(startedAt);
        step.setInputPayload(serializeContext(globalContext));
        step = stepExecutionRepository.save(step);

        if (broadcaster != null && execution.getWorkflow() != null) {
            broadcaster.broadcastNodeStarted(companyId, execution.getWorkflow().getId(), execution.getId(),
                    step.getId(), node.getId(), node.getNodeType(), step.getNodeName());
        }

        NodeExecutionHandler handler = nodeRegistry.getHandler(node.getNodeType())
                .orElse(null);

        NodeExecutionOutput output;
        if (handler == null) {
            output = NodeExecutionOutput.failure("Unsupported or unregistered node type: '" + node.getNodeType() + "'");
        } else {
            try {
                NodeExecutionContext ctx = NodeExecutionContext.builder()
                        .executionId(execution.getId())
                        .companyId(companyId)
                        .nodeId(node.getId())
                        .nodeType(node.getNodeType())
                        .version(node.getVersion())
                        .fullContext(globalContext)
                        .build();

                output = handler.execute(ctx, node.getConfiguration(), globalContext);
            } catch (Exception ex) {
                log.error("Error executing node {} in execution {}", node.getId(), execution.getId(), ex);
                output = NodeExecutionOutput.failure(ex.getMessage());
            }
        }

        LocalDateTime completedAt = LocalDateTime.now();
        step.setStatus(output.getStatus());
        step.setOutputPayload(serializeContext(output.getOutputData()));
        step.setErrorDetails(output.getErrorMessage());
        step.setCompletedAt(completedAt);
        step.setDurationMs(Duration.between(startedAt, completedAt).toMillis());
        stepExecutionRepository.save(step);

        if (broadcaster != null && execution.getWorkflow() != null) {
            if (output.getStatus() == AutomationStepStatus.COMPLETED) {
                broadcaster.broadcastNodeCompleted(companyId, execution.getWorkflow().getId(), execution.getId(),
                        step.getId(), node.getId(), node.getNodeType(), step.getDurationMs(), output.getOutputData(), output.getSelectedBranch());
            } else if (output.getStatus() == AutomationStepStatus.FAILED) {
                broadcaster.broadcastNodeFailed(companyId, execution.getWorkflow().getId(), execution.getId(),
                        step.getId(), node.getId(), node.getNodeType(), step.getDurationMs(), output.getErrorMessage());
            }
        }

        return output;
    }

    /**
     * Transactionally coordinates fan-in join gates using the database table automation_branch_coordination.
     * Guarantees that downstream join nodes execute only after ALL expected parent branches finish.
     */
    private boolean coordinateJoin(AutomationExecution execution,
                                    String joinNodeId,
                                    String completingParentNodeId,
                                    CompiledDag dag,
                                    UUID companyId,
                                    Map<String, Object> branchData) {
        int expectedBranches = dag.getIncoming(joinNodeId).size();

        AutomationBranchCoordination coord = branchCoordinationRepository
                .findByExecution_IdAndJoinNodeIdAndCompanyId(execution.getId(), joinNodeId, companyId)
                .orElseGet(() -> AutomationBranchCoordination.builder()
                        .companyId(companyId)
                        .execution(execution)
                        .joinNodeId(joinNodeId)
                        .expectedBranches(expectedBranches)
                        .completedBranches(0)
                        .status(BranchCoordinationStatus.WAITING)
                        .branchOutputs("{}")
                        .version(0L)
                        .build());

        // Increment branches completed
        int newCompleted = coord.getCompletedBranches() + 1;
        coord.setCompletedBranches(newCompleted);
        coord.setUpdatedAt(LocalDateTime.now());

        // Append branch data
        Map<String, Object> outputs = parseContextData(coord.getBranchOutputs());
        outputs.put(completingParentNodeId, branchData);
        coord.setBranchOutputs(serializeContext(outputs));

        if (newCompleted >= expectedBranches) {
            coord.setStatus(BranchCoordinationStatus.SATISFIED);
            branchCoordinationRepository.save(coord);
            log.info("Join gate on node {} in execution {} is SATISFIED ({}/{} branches completed). Scheduling join node.",
                    joinNodeId, execution.getId(), newCompleted, expectedBranches);
            return true;
        } else {
            branchCoordinationRepository.save(coord);
            log.debug("Join gate on node {} in execution {} waiting ({}/{} branches completed).",
                    joinNodeId, execution.getId(), newCompleted, expectedBranches);
            return false;
        }
    }

    private String resolvePinnedGraph(AutomationExecution execution) {
        if (execution.getWorkflowVersion() != null) {
            return execution.getWorkflowVersion().getPublishedGraph();
        }
        if (execution.getWorkflow() != null && StringUtils.hasText(execution.getWorkflow().getDraftGraph())) {
            return execution.getWorkflow().getDraftGraph();
        }
        throw new WorkflowValidationException("No valid graph payload found for execution: " + execution.getId());
    }

    private Map<String, Object> parseContextData(String json) {
        if (!StringUtils.hasText(json)) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            return new HashMap<>();
        }
    }

    private String serializeContext(Map<String, Object> map) {
        if (map == null) return "{}";
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
