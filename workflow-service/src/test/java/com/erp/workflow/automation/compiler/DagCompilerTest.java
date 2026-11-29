package com.erp.workflow.automation.compiler;

import com.erp.workflow.automation.compiler.model.AutomationGraphDefinition;
import com.erp.workflow.automation.compiler.model.CompiledDag;
import com.erp.workflow.automation.compiler.model.GraphEdgeDefinition;
import com.erp.workflow.automation.compiler.model.GraphNodeDefinition;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DagCompilerTest {

    private DagCompiler dagCompiler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        dagCompiler = new DagCompiler(objectMapper);
    }

    @Test
    @DisplayName("Should successfully compile a linear DAG and produce valid topological order")
    void testCompileLinearWorkflowSuccess() {
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger-1").type("trigger_event").label("ERP Event Trigger").build(),
                GraphNodeDefinition.builder().id("step-1").type("set_variable").label("Set Vars").build(),
                GraphNodeDefinition.builder().id("step-2").type("delay").label("Wait 5m").build(),
                GraphNodeDefinition.builder().id("step-3").type("set_variable").label("Update Status").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger-1").target("step-1").build(),
                GraphEdgeDefinition.builder().id("e2").source("step-1").target("step-2").build(),
                GraphEdgeDefinition.builder().id("e3").source("step-2").target("step-3").build()
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        CompiledDag dag = dagCompiler.compile(graph);

        assertNotNull(dag);
        assertEquals("trigger-1", dag.getRootTriggerNode().getId());
        assertEquals(4, dag.getTopologicalOrder().size());
        assertEquals(List.of("trigger-1", "step-1", "step-2", "step-3"), dag.getTopologicalOrder());
        assertTrue(dag.getTerminalNodes().contains("step-3"));
        assertEquals(0, dag.getJoinNodes().size());
    }

    @Test
    @DisplayName("Should detect directed cycle and throw WorkflowValidationException")
    void testCycleDetectionThrowsException() {
        // trigger -> A -> B -> C -> A (cycle among A, B, C)
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger-1").type("trigger_webhook").label("Webhook").build(),
                GraphNodeDefinition.builder().id("node-A").type("set_variable").label("A").build(),
                GraphNodeDefinition.builder().id("node-B").type("set_variable").label("B").build(),
                GraphNodeDefinition.builder().id("node-C").type("set_variable").label("C").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger-1").target("node-A").build(),
                GraphEdgeDefinition.builder().id("e2").source("node-A").target("node-B").build(),
                GraphEdgeDefinition.builder().id("e3").source("node-B").target("node-C").build(),
                GraphEdgeDefinition.builder().id("e4").source("node-C").target("node-A").build() // Cycle!
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        WorkflowValidationException ex = assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(graph));
        assertTrue(ex.getMessage().contains("Directed cycle detected"), "Exception should mention cycle detection: " + ex.getMessage());
    }

    @Test
    @DisplayName("Should reject self-loop edge on a node")
    void testSelfLoopDetectionThrowsException() {
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger-1").type("trigger_schedule").label("Cron").build(),
                GraphNodeDefinition.builder().id("node-A").type("set_variable").label("A").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger-1").target("node-A").build(),
                GraphEdgeDefinition.builder().id("e2").source("node-A").target("node-A").build() // Self-loop!
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        WorkflowValidationException ex = assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(graph));
        assertTrue(ex.getMessage().contains("Self-loop detected"), "Exception should mention self-loop: " + ex.getMessage());
    }

    @Test
    @DisplayName("Should detect orphan/unreachable node disconnected from trigger")
    void testOrphanNodeThrowsException() {
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger-1").type("trigger_event").label("Trigger").build(),
                GraphNodeDefinition.builder().id("node-connected").type("set_variable").label("Connected").build(),
                GraphNodeDefinition.builder().id("node-orphan").type("set_variable").label("Orphan").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger-1").target("node-connected").build()
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        WorkflowValidationException ex = assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(graph));
        assertTrue(ex.getMessage().contains("Orphan / unreachable node detected"), "Exception should mention orphan node: " + ex.getMessage());
    }

    @Test
    @DisplayName("Should reject workflow without any trigger node")
    void testNoTriggerNodeThrowsException() {
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("node-1").type("set_variable").label("Step 1").build(),
                GraphNodeDefinition.builder().id("node-2").type("set_variable").label("Step 2").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("node-1").target("node-2").build()
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        WorkflowValidationException ex = assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(graph));
        assertTrue(ex.getMessage().contains("at least one valid Trigger node"), "Exception should mention missing trigger: " + ex.getMessage());
    }

    @Test
    @DisplayName("Should reject workflow with multiple trigger nodes")
    void testMultipleTriggersThrowsException() {
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger-1").type("trigger_event").label("Trigger 1").build(),
                GraphNodeDefinition.builder().id("trigger-2").type("trigger_webhook").label("Trigger 2").build(),
                GraphNodeDefinition.builder().id("step-1").type("set_variable").label("Step 1").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger-1").target("step-1").build(),
                GraphEdgeDefinition.builder().id("e2").source("trigger-2").target("step-1").build()
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        WorkflowValidationException ex = assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(graph));
        assertTrue(ex.getMessage().contains("Only single-entry workflows are permitted"), "Exception should mention multiple triggers: " + ex.getMessage());
    }

    @Test
    @DisplayName("Should correctly identify fan-out and fan-in join nodes")
    void testFanOutAndFanInJoinDetection() {
        // Trigger -> Split -> (Branch A, Branch B) -> Join -> End
        List<GraphNodeDefinition> nodes = List.of(
                GraphNodeDefinition.builder().id("trigger").type("trigger_event").label("Start").build(),
                GraphNodeDefinition.builder().id("split").type("if_condition").label("Split Branch").build(),
                GraphNodeDefinition.builder().id("branch-a").type("set_variable").label("Branch A").build(),
                GraphNodeDefinition.builder().id("branch-b").type("set_variable").label("Branch B").build(),
                GraphNodeDefinition.builder().id("join-node").type("set_variable").label("Join Gate").build(),
                GraphNodeDefinition.builder().id("end-node").type("set_variable").label("Final End").build()
        );

        List<GraphEdgeDefinition> edges = List.of(
                GraphEdgeDefinition.builder().id("e1").source("trigger").target("split").build(),
                GraphEdgeDefinition.builder().id("e2").source("split").target("branch-a").sourcePort("true").build(),
                GraphEdgeDefinition.builder().id("e3").source("split").target("branch-b").sourcePort("false").build(),
                GraphEdgeDefinition.builder().id("e4").source("branch-a").target("join-node").build(),
                GraphEdgeDefinition.builder().id("e5").source("branch-b").target("join-node").build(),
                GraphEdgeDefinition.builder().id("e6").source("join-node").target("end-node").build()
        );

        AutomationGraphDefinition graph = AutomationGraphDefinition.builder()
                .nodes(nodes)
                .edges(edges)
                .build();

        CompiledDag dag = dagCompiler.compile(graph);

        assertNotNull(dag);
        assertTrue(dag.isJoinNode("join-node"), "join-node must be detected as a join gate (fan-in)");
        assertFalse(dag.isJoinNode("branch-a"));
        assertFalse(dag.isJoinNode("split"));
        assertEquals(1, dag.getJoinNodes().size());
        assertTrue(dag.getTerminalNodes().contains("end-node"));
        assertEquals(2, dag.getIncoming("join-node").size());
        assertEquals(2, dag.getOutgoing("split").size());
    }

    @Test
    @DisplayName("Should parse and compile valid JSON string payload")
    void testCompileJsonPayloadSuccess() throws Exception {
        String json = """
        {
            "schemaVersion": "1.0",
            "nodes": [
                { "id": "t1", "nodeType": "trigger_event", "label": "On Order Created" },
                { "id": "s1", "nodeType": "set_variable", "label": "Set Total" }
            ],
            "edges": [
                { "id": "e1", "source": "t1", "target": "s1" }
            ]
        }
        """;

        CompiledDag dag = dagCompiler.compile(json);
        assertNotNull(dag);
        assertEquals("t1", dag.getRootTriggerNode().getId());
        assertEquals(2, dag.getTopologicalOrder().size());
    }

    @Test
    @DisplayName("Should reject empty or null graph payloads")
    void testEmptyPayloadValidation() {
        assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(""));
        assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile((String) null));
        assertThrows(WorkflowValidationException.class, () -> dagCompiler.compile(AutomationGraphDefinition.builder().build()));
    }
}
