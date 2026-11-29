package com.erp.workflow.automation.compiler.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class AutomationGraphDefinition {

    @Builder.Default
    private String schemaVersion = "1.0";

    @Builder.Default
    private WorkflowSettings settings = new WorkflowSettings();

    @Builder.Default
    private List<GraphNodeDefinition> nodes = new ArrayList<>();

    @Builder.Default
    private List<GraphEdgeDefinition> edges = new ArrayList<>();
}
