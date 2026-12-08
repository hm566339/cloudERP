package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryAdvanceRequest {
    @NotNull private UUID employeeId;
    @NotNull private LocalDate requestDate;
    @NotNull @DecimalMin("0.01") private BigDecimal amount;
    @Min(1) @Max(12) private Integer deductionMonth;
    @Min(2000) @Max(2100) private Integer deductionYear;
    private String reason;
}
