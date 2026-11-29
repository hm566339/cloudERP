package com.erp.workflow.automation.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishAutomationWorkflowRequest {

    private String changeSummary;

    @Builder.Default
    private boolean activateImmediately = true;
}
