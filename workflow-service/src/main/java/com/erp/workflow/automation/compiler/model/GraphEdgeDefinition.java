package com.erp.workflow.automation.compiler.model;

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
    private String sourcePort = "default"; // e.g. "default", "true", "false", "case-1"
    
    @Builder.Default
    private String targetPort = "default";
    
    private String label;
}
