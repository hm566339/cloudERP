package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeSalaryComponentRequest {
    @NotNull private UUID employeeSalaryId;
    @NotNull private UUID salaryComponentId;
    @NotNull @DecimalMin("0.00") private BigDecimal monthlyAmount;
}
