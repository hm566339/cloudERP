package com.mark2.hrms.employee.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeEmploymentHistoryRequest {
    @NotNull private UUID employeeId;
    @NotBlank @Size(max = 50) private String eventType;
    @NotNull private LocalDate effectiveDate;
    private UUID fromBranchId;
    private UUID toBranchId;
    private UUID fromDepartmentId;
    private UUID toDepartmentId;
    private UUID fromDesignationId;
    private UUID toDesignationId;
    private String remarks;
}
