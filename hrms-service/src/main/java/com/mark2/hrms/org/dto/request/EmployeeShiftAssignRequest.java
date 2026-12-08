package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeShiftAssignRequest {
    @NotNull private UUID employeeId;
    @NotNull private UUID shiftId;
    @NotNull private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Boolean isPrimary;
}
