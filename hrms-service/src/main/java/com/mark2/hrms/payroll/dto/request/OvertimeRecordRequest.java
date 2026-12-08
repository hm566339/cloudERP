package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OvertimeRecordRequest {
    @NotNull private UUID employeeId;
    @NotNull private LocalDate overtimeDate;
    @NotNull @DecimalMin("0.01") private BigDecimal hours;
    @DecimalMin("1.00") private BigDecimal rateMultiplier;
    @DecimalMin("0.00") private BigDecimal amount;
    private String remarks;
}
