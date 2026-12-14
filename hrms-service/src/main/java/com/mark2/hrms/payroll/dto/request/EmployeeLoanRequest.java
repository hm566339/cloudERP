package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeLoanRequest {
    @NotNull private UUID employeeId;
    private Boolean autoGenerateCode;
    @Size(max = 40) private String loanCode;
    @NotNull @DecimalMin("0.01") private BigDecimal principalAmount;
    @DecimalMin("0.00") private BigDecimal interestRate;
    @Min(1) private Integer tenureMonths;
    @NotNull @DecimalMin("0.01") private BigDecimal emiAmount;
    @NotNull @DecimalMin("0.00") private BigDecimal outstandingAmount;
    @NotNull @Min(1) @Max(12) private Integer startMonth;
    @NotNull @Min(2000) @Max(2100) private Integer startYear;
    @Size(max = 30) private String status;
}
