package com.erp.crm.modules.activity.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivityRequest {

    private String entityType;

    private UUID entityId;

    private String relatedEntityType;

    private UUID relatedEntityId;

    @NotBlank(message = "Activity type is required (e.g. CALL, EMAIL, MEETING, NOTE)")
    private String activityType;

    @NotBlank(message = "Subject is required")
    private String subject;

    private String description;

    private String notes;

    private Boolean isAutomated;

    private LocalDateTime activityAt;

    private Integer durationMinutes;

    private Integer durationSeconds;

    private String outcome;

    private String callOutcome;

    private UUID performedByUserId;

    private String performedByName;

    private LocalDateTime nextFollowUpDate;
}

