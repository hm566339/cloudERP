package com.erp.workflow.automation.compiler.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class GraphNodeDefinition {

    private String id;
    
    @JsonAlias({"nodeType"})
    private String type; // e.g. "triggerNode", "actionNode", "conditionNode", "delayNode"
    
    @Builder.Default
    private int version = 1;
    
    private String label;
    
    @Builder.Default
    private Map<String, Object> configuration = new HashMap<>();
    
    @Builder.Default
    private Map<String, Object> position = new HashMap<>();

    public String getNodeType() {
        if (configuration != null && configuration.containsKey("nodeType")) {
            return String.valueOf(configuration.get("nodeType"));
        }
        return type;
    }
}
