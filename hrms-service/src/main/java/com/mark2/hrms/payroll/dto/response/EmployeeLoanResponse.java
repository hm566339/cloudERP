package com.mark2.hrms.payroll.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeLoanResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private String loanCode;
    private BigDecimal principalAmount;
    private BigDecimal interestRate;
    private Integer tenureMonths;
    private BigDecimal emiAmount;
    private BigDecimal outstandingAmount;
    private Integer startMonth;
    private Integer startYear;
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
