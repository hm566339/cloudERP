package com.erp.crm.modules.activity.dto.request;

import com.erp.crm.modules.activity.enums.TaskPriority;
import com.erp.crm.modules.activity.enums.TaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskRequest {

    private String entityType;

    private UUID entityId;

    private String relatedEntityType;

    private UUID relatedEntityId;

    @Builder.Default
    private TaskType taskType = TaskType.FOLLOW_UP;

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @Builder.Default
    private TaskPriority priority = TaskPriority.MEDIUM;

    private LocalDate dueDate;

    private Integer dueInDays;

    private String dueOffset;

    private LocalTime dueTime;

    private UUID assignedToUserId;

    private UUID assignedTo;

    private String createdBySource;

    private LocalDateTime reminderAt;

    private Boolean idempotent;
}

