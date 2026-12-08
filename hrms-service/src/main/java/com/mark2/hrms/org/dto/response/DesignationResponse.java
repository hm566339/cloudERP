package com.mark2.hrms.org.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DesignationResponse {
    private UUID id;
    private UUID companyId;
    private UUID departmentId;
    private String code;
    private String title;
    private Integer gradeLevel;
    private String description;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
