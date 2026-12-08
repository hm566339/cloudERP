package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollArrearRequest {
    @NotNull private UUID employeeId;
    @NotNull private UUID employeeSalaryId;
    private UUID payrollItemId;
    @NotNull @Min(1) @Max(12) private Integer arrearMonth;
    @NotNull @Min(2000) @Max(2100) private Integer arrearYear;
    @NotNull private BigDecimal amount;
    @Size(max = 30) private String status;
}
