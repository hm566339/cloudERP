package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeSalaryRequest {
    @NotNull private UUID employeeId;
    private UUID salaryStructureId;
    @NotNull private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    @NotNull @DecimalMin("0.00") private BigDecimal ctcMonthly;
    private Boolean pfApplicable;
    private Boolean esiApplicable;
    private Boolean ptApplicable;
    private Boolean lwfApplicable;
    @Size(max = 20) private String tdsRegime;
    @DecimalMin("0.00") private BigDecimal tdsMonthlyOverride;
    private Boolean isCurrent;
    private String revisionReason;
}
