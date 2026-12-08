package com.mark2.hrms.org.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeShiftAssignResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private UUID shiftId;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Boolean isPrimary;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
