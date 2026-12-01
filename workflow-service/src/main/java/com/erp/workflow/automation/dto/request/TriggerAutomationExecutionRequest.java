package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerAutomationExecutionRequest {

    private UUID workflowVersionId;

    @Builder.Default
    private AutomationTriggerSource triggerSource = AutomationTriggerSource.MANUAL_TEST;

    @JsonAlias("payload")
    @JsonDeserialize(using = RawJsonStringDeserializer.class)
    private String triggerPayload;

    private String idempotencyKey;
}
