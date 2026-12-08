package com.mark2.hrms.payroll.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LoanRepaymentResponse {
    private UUID id;
    private UUID companyId;
    private UUID loanId;
    private UUID payrollItemId;
    private LocalDate repaymentDate;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private OffsetDateTime createdAt;
}
