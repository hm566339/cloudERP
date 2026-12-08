package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.PayrollRunType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollRunRequest {
    @NotNull @Min(1) @Max(12) private Integer payrollMonth;
    @NotNull @Min(2000) @Max(2100) private Integer payrollYear;
    private PayrollRunType runType;
    @Min(1) private Integer runNumber;
    @NotNull private LocalDate periodStart;
    @NotNull private LocalDate periodEnd;
    @Size(max = 64) private String correlationId;
    private String notes;
}
