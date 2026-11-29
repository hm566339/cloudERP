package com.erp.workflow.automation.compiler.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkflowSettings {

    @Builder.Default
    private int executionTimeoutSeconds = 300;

    @Builder.Default
    private String errorHandlingPolicy = "STOP_ON_ERROR"; // "STOP_ON_ERROR", "CONTINUE", "RETRY"

    @Builder.Default
    private int maxRetries = 3;

    @Builder.Default
    private int retryBackoffMultiplier = 2;
}
