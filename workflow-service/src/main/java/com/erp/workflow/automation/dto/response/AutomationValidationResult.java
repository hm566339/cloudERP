package com.erp.workflow.automation.dto.response;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationValidationResult {

    private boolean valid;
    
    @Builder.Default
    private List<String> errors = new ArrayList<>();
    
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
    
    private Integer nodeCount;
    private Integer edgeCount;
    private String triggerNodeId;

    public static AutomationValidationResult success(int nodeCount, int edgeCount, String triggerNodeId) {
        return AutomationValidationResult.builder()
                .valid(true)
                .nodeCount(nodeCount)
                .edgeCount(edgeCount)
                .triggerNodeId(triggerNodeId)
                .build();
    }

    public static AutomationValidationResult failure(List<String> errors) {
        return AutomationValidationResult.builder()
                .valid(false)
                .errors(errors != null ? errors : new ArrayList<>())
                .build();
    }
}
