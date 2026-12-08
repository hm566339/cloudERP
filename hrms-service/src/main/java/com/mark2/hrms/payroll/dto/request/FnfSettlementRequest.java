package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FnfSettlementRequest {
    @NotNull private UUID employeeId;
    private UUID payrollRunId;
    @NotNull private LocalDate exitDate;
    @DecimalMin("0.00") private BigDecimal leaveEncashmentDays;
    @DecimalMin("0.00") private BigDecimal leaveEncashmentAmount;
    @DecimalMin("0.00") private BigDecimal gratuityAmount;
    @DecimalMin("0.00") private BigDecimal noticeRecoveryAmount;
    @DecimalMin("0.00") private BigDecimal loanRecoveryAmount;
    private BigDecimal netSettlementAmount;
}
