package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LoanRepaymentRequest {
    @NotNull private UUID loanId;
    private UUID payrollItemId;
    @NotNull private LocalDate repaymentDate;
    @NotNull @DecimalMin("0.01") private BigDecimal amount;
    @NotNull @DecimalMin("0.00") private BigDecimal balanceAfter;
}
