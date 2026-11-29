package com.erp.workflow.automation.compiler.model;

import lombok.*;

import java.util.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompiledDag {

    private AutomationGraphDefinition graphDefinition;
    private GraphNodeDefinition rootTriggerNode;
    
    @Builder.Default
    private List<String> topologicalOrder = new ArrayList<>();
    
    @Builder.Default
    private Map<String, List<GraphEdgeDefinition>> outgoingEdges = new HashMap<>();
    
    @Builder.Default
    private Map<String, List<GraphEdgeDefinition>> incomingEdges = new HashMap<>();
    
    @Builder.Default
    private Map<String, GraphNodeDefinition> nodeLookup = new HashMap<>();
    
    @Builder.Default
    private Set<String> joinNodes = new HashSet<>();
    
    @Builder.Default
    private Set<String> terminalNodes = new HashSet<>();

    public GraphNodeDefinition getNode(String nodeId) {
        return nodeLookup.get(nodeId);
    }

    public List<GraphEdgeDefinition> getOutgoing(String nodeId) {
        return outgoingEdges.getOrDefault(nodeId, Collections.emptyList());
    }

    public List<GraphEdgeDefinition> getIncoming(String nodeId) {
        return incomingEdges.getOrDefault(nodeId, Collections.emptyList());
    }

    public boolean isJoinNode(String nodeId) {
        return joinNodes.contains(nodeId);
    }

    public boolean isTerminalNode(String nodeId) {
        return terminalNodes.contains(nodeId);
    }
}
