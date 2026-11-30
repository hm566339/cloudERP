package com.erp.workflow.automation.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.Map;

/**
 * Payload for publishing domain events to trigger active Automation Studio workflows.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishDomainEventRequest {

    @NotBlank(message = "eventName is required")
    private String eventName;

    private String documentType;

    private String documentId;

    private String documentNumber;

    private String sourceService;

    private Map<String, Object> payload;
}
