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

    private Map<String, Object> data;

    @SuppressWarnings("unchecked")
    public Map<String, Object> getConfiguration() {
        if ((configuration == null || configuration.isEmpty()) && data != null && data.get("configuration") instanceof Map<?, ?> dataCfg) {
            Map<String, Object> resolved = new HashMap<>();
            dataCfg.forEach((k, v) -> {
                if (k != null) {
                    resolved.put(String.valueOf(k), v);
                }
            });
            return resolved;
        }
        return configuration;
    }

    public String getLabel() {
        if ((label == null || label.isBlank()) && data != null && data.get("label") != null) {
            return String.valueOf(data.get("label"));
        }
        return label;
    }

    public String getNodeType() {
        if (data != null && data.get("nodeType") != null) {
            String dataNodeType = String.valueOf(data.get("nodeType"));
            if (!dataNodeType.isBlank()) {
                return dataNodeType;
            }
        }
        if (configuration != null && configuration.containsKey("nodeType")) {
            return String.valueOf(configuration.get("nodeType"));
        }
        return type;
    }
}
