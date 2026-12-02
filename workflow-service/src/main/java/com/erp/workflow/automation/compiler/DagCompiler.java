package com.erp.workflow.automation.compiler;

import com.erp.workflow.automation.compiler.model.*;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class DagCompiler {

    private final ObjectMapper objectMapper;

    /**
     * Parses and compiles a raw JSON graph string into a validated, executable Directed Acyclic Graph (DAG).
     *
     * @param graphJson Raw JSON graph payload
     * @return CompiledDag ready for runtime execution
     * @throws WorkflowValidationException if the graph contains cycles, disconnected components, or invalid syntax
     */
    public CompiledDag compile(String graphJson) {
        if (!StringUtils.hasText(graphJson)) {
            throw new WorkflowValidationException("Workflow graph JSON payload is empty.");
        }

        AutomationGraphDefinition graph;
        try {
            graph = objectMapper.readValue(graphJson, AutomationGraphDefinition.class);
        } catch (Exception ex) {
            throw new WorkflowValidationException("Failed to parse workflow graph JSON: " + ex.getMessage());
        }

        return compile(graph);
    }

    /**
     * Compiles an AutomationGraphDefinition into an execution-ready CompiledDag.
     */
    public CompiledDag compile(AutomationGraphDefinition graph) {
        List<String> errors = new ArrayList<>();

        if (graph.getNodes() == null || graph.getNodes().isEmpty()) {
            throw new WorkflowValidationException("Workflow graph must contain at least one node.");
        }

        Map<String, GraphNodeDefinition> nodeLookup = new LinkedHashMap<>();
        Map<String, List<GraphEdgeDefinition>> outgoing = new HashMap<>();
        Map<String, List<GraphEdgeDefinition>> incoming = new HashMap<>();
        Set<String> joinNodes = new HashSet<>();
        Set<String> terminalNodes = new HashSet<>();

        // 1. Validate Unique Node IDs & Node Integrity (normalize ReactFlow 'data' wrapper if present)
        for (GraphNodeDefinition node : graph.getNodes()) {
            if (!StringUtils.hasText(node.getId())) {
                errors.add("Each node must possess a non-empty, unique 'id'.");
                continue;
            }
            if (node.getData() != null) {
                node.setType(node.getNodeType());
                node.setLabel(node.getLabel());
                node.setConfiguration(node.getConfiguration());
            }
            String nodeId = node.getId().trim();
            if (nodeLookup.containsKey(nodeId)) {
                errors.add("Duplicate node ID detected: '" + nodeId + "'. Node IDs must be globally unique within the graph.");
            }
            nodeLookup.put(nodeId, node);
            outgoing.put(nodeId, new ArrayList<>());
            incoming.put(nodeId, new ArrayList<>());
        }

        // 2. Validate Edge References & Self-Loops
        if (graph.getEdges() != null) {
            for (GraphEdgeDefinition edge : graph.getEdges()) {
                String src = edge.getSource() != null ? edge.getSource().trim() : null;
                String tgt = edge.getTarget() != null ? edge.getTarget().trim() : null;

                if (!StringUtils.hasText(src) || !nodeLookup.containsKey(src)) {
                    errors.add("Edge '" + edge.getId() + "' specifies an invalid or non-existent source node: '" + src + "'.");
                }
                if (!StringUtils.hasText(tgt) || !nodeLookup.containsKey(tgt)) {
                    errors.add("Edge '" + edge.getId() + "' specifies an invalid or non-existent target node: '" + tgt + "'.");
                }
                if (src != null && src.equals(tgt)) {
                    errors.add("Self-loop detected on node '" + src + "'. A node cannot connect directly to itself.");
                }

                if (src != null && tgt != null && nodeLookup.containsKey(src) && nodeLookup.containsKey(tgt)) {
                    outgoing.get(src).add(edge);
                    incoming.get(tgt).add(edge);
                }
            }
        }

        // 3. Identify Root Trigger Node(s)
        List<GraphNodeDefinition> triggers = new ArrayList<>();
        for (GraphNodeDefinition node : nodeLookup.values()) {
            String nodeType = node.getNodeType() != null ? node.getNodeType().toLowerCase() : "";
            String type = node.getType() != null ? node.getType().toLowerCase() : "";

            if (nodeType.contains("trigger") || type.contains("trigger")) {
                triggers.add(node);
                // Trigger nodes should have 0 incoming edges
                if (!incoming.get(node.getId()).isEmpty()) {
                    errors.add("Trigger node '" + node.getId() + "' has incoming edges. Trigger nodes must be entry points.");
                }
            }
        }

        if (triggers.isEmpty()) {
            errors.add("Workflow must have at least one valid Trigger node (e.g. ERP Event, Webhook, Schedule).");
        }
        if (triggers.size() > 1) {
            errors.add("Workflow currently contains " + triggers.size() + " triggers. Only single-entry workflows are permitted.");
        }

        // 4. Identify Join Nodes (Fan-In) & Terminal Nodes
        for (Map.Entry<String, List<GraphEdgeDefinition>> entry : incoming.entrySet()) {
            if (entry.getValue().size() > 1) {
                joinNodes.add(entry.getKey());
            }
        }
        for (Map.Entry<String, List<GraphEdgeDefinition>> entry : outgoing.entrySet()) {
            if (entry.getValue().isEmpty()) {
                terminalNodes.add(entry.getKey());
            }
        }

        // 5. Detect Cycles using Depth-First Search with 3-Coloring
        // 0 = UNVISITED (White), 1 = VISITING (Gray, in current recursion stack), 2 = VISITED (Black)
        Map<String, Integer> visitState = new HashMap<>();
        for (String nodeId : nodeLookup.keySet()) {
            visitState.put(nodeId, 0);
        }

        List<String> cyclePath = new ArrayList<>();
        for (String nodeId : nodeLookup.keySet()) {
            if (visitState.get(nodeId) == 0) {
                if (detectCycleDfs(nodeId, outgoing, visitState, cyclePath)) {
                    errors.add("Directed cycle detected in graph: " + String.join(" -> ", cyclePath) + ". Graph must be a strictly acyclic DAG.");
                    break;
                }
            }
        }

        // 6. Verify Reachability from Trigger
        if (triggers.size() == 1) {
            String rootId = triggers.get(0).getId();
            Set<String> reachable = new HashSet<>();
            collectReachable(rootId, outgoing, reachable);

            for (String nodeId : nodeLookup.keySet()) {
                if (!reachable.contains(nodeId)) {
                    errors.add("Orphan / unreachable node detected: '" + nodeId + "'. All nodes must be reachable from the Trigger.");
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new WorkflowValidationException("Workflow compilation failed: " + String.join("; ", errors));
        }

        // 7. Compute Topological Sort (Kahn's Algorithm)
        List<String> topologicalOrder = computeTopologicalOrder(nodeLookup.keySet(), outgoing, incoming);

        GraphNodeDefinition rootTrigger = triggers.get(0);

        log.debug("Successfully compiled DAG for workflow trigger '{}' with {} nodes, {} edges, {} join gates.",
                rootTrigger.getId(), nodeLookup.size(), graph.getEdges() != null ? graph.getEdges().size() : 0, joinNodes.size());

        return CompiledDag.builder()
                .graphDefinition(graph)
                .rootTriggerNode(rootTrigger)
                .topologicalOrder(topologicalOrder)
                .outgoingEdges(outgoing)
                .incomingEdges(incoming)
                .nodeLookup(nodeLookup)
                .joinNodes(joinNodes)
                .terminalNodes(terminalNodes)
                .build();
    }

    private boolean detectCycleDfs(String current, Map<String, List<GraphEdgeDefinition>> outgoing,
                                   Map<String, Integer> state, List<String> path) {
        state.put(current, 1); // Mark as currently visiting (in stack)
        path.add(current);

        for (GraphEdgeDefinition edge : outgoing.getOrDefault(current, Collections.emptyList())) {
            String neighbor = edge.getTarget();
            Integer neighborState = state.get(neighbor);

            if (neighborState != null) {
                if (neighborState == 1) {
                    // Back-edge found -> Cycle!
                    path.add(neighbor);
                    return true;
                }
                if (neighborState == 0) {
                    if (detectCycleDfs(neighbor, outgoing, state, path)) {
                        return true;
                    }
                }
            }
        }

        state.put(current, 2); // Mark as fully visited
        path.remove(path.size() - 1);
        return false;
    }

    private void collectReachable(String current, Map<String, List<GraphEdgeDefinition>> outgoing, Set<String> reachable) {
        if (!reachable.add(current)) {
            return;
        }
        for (GraphEdgeDefinition edge : outgoing.getOrDefault(current, Collections.emptyList())) {
            collectReachable(edge.getTarget(), outgoing, reachable);
        }
    }

    private List<String> computeTopologicalOrder(Set<String> allNodes,
                                                Map<String, List<GraphEdgeDefinition>> outgoing,
                                                Map<String, List<GraphEdgeDefinition>> incoming) {
        Map<String, Integer> inDegree = new HashMap<>();
        for (String nodeId : allNodes) {
            inDegree.put(nodeId, incoming.getOrDefault(nodeId, Collections.emptyList()).size());
        }

        Queue<String> zeroInDegreeQueue = new LinkedList<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                zeroInDegreeQueue.add(entry.getKey());
            }
        }

        List<String> result = new ArrayList<>();
        while (!zeroInDegreeQueue.isEmpty()) {
            String u = zeroInDegreeQueue.poll();
            result.add(u);

            for (GraphEdgeDefinition edge : outgoing.getOrDefault(u, Collections.emptyList())) {
                String v = edge.getTarget();
                int newDegree = inDegree.get(v) - 1;
                inDegree.put(v, newDegree);
                if (newDegree == 0) {
                    zeroInDegreeQueue.add(v);
                }
            }
        }

        return result;
    }
}
