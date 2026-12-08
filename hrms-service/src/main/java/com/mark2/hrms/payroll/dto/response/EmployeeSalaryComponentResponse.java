package com.mark2.hrms.payroll.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeSalaryComponentResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeSalaryId;
    private UUID salaryComponentId;
    private BigDecimal monthlyAmount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
