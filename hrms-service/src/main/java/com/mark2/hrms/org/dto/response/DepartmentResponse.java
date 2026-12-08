package com.mark2.hrms.org.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DepartmentResponse {
    private UUID id;
    private UUID companyId;
    private UUID branchId;
    private UUID parentDepartmentId;
    private UUID headEmployeeId;
    private UUID accountCostCenterId;
    private String code;
    private String name;
    private String description;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
