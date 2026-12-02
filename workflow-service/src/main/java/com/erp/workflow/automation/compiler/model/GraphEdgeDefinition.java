package com.erp.workflow.automation.compiler.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class GraphEdgeDefinition {

    private String id;
    private String source;
    private String target;
    
    @Builder.Default
    @JsonAlias({"sourceHandle"})
    private String sourcePort = "default"; // e.g. "default", "true", "false", "case-1"
    
    @Builder.Default
    @JsonAlias({"targetHandle"})
    private String targetPort = "default";
    
    private String label;
}
