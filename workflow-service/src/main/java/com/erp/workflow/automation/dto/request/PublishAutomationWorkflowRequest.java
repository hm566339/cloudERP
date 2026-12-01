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
    private Boolean activateImmediately = Boolean.TRUE;

    /**
     * Null-safe primitive helper so omitted or null JSON values default to true.
     */
    public boolean isActivateImmediately() {
        return !Boolean.FALSE.equals(activateImmediately);
    }
}
