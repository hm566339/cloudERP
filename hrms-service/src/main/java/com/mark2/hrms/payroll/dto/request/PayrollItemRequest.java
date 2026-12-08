package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollItemRequest {
    @NotNull private UUID payrollRunId;
    @NotNull private UUID employeeId;
    private UUID salaryRevisionId;
    private UUID fnfSettlementId;
    @Min(1) private Integer calculationVersion;
    @DecimalMin("0.00") private BigDecimal workingDays;
    @DecimalMin("0.00") private BigDecimal presentDays;
    @DecimalMin("0.00") private BigDecimal absentDays;
    @DecimalMin("0.00") private BigDecimal paidLeaveDays;
    @DecimalMin("0.00") private BigDecimal lwpDays;
    @DecimalMin("0.00") private BigDecimal overtimeHours;
    @DecimalMin("0.00") private BigDecimal arrearsPay;
    @DecimalMin("0.00") private BigDecimal otherDeductions;
    private Boolean isOnHold;
    private String holdReason;
    private PaymentStatus paymentStatus;
    @Size(max = 120) private String bankReference;
}
