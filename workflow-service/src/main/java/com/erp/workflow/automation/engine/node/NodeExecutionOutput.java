package com.erp.workflow.automation.engine.node;

import com.erp.workflow.automation.enums.AutomationStepStatus;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NodeExecutionOutput {

    @Builder.Default
    private AutomationStepStatus status = AutomationStepStatus.COMPLETED;

    @Builder.Default
    private Map<String, Object> outputData = new HashMap<>();

    @Builder.Default
    private String selectedBranch = "default"; // "default", "true", "false", or port name

    private String errorMessage;

    public static NodeExecutionOutput success(Map<String, Object> data) {
        return NodeExecutionOutput.builder()
                .status(AutomationStepStatus.COMPLETED)
                .outputData(data != null ? data : new HashMap<>())
                .selectedBranch("default")
                .build();
    }

    public static NodeExecutionOutput branch(String branchName, Map<String, Object> data) {
        return NodeExecutionOutput.builder()
                .status(AutomationStepStatus.COMPLETED)
                .outputData(data != null ? data : new HashMap<>())
                .selectedBranch(branchName != null ? branchName : "default")
                .build();
    }

    public static NodeExecutionOutput failure(String errorMessage) {
        return NodeExecutionOutput.builder()
                .status(AutomationStepStatus.FAILED)
                .errorMessage(errorMessage)
                .build();
    }
}
