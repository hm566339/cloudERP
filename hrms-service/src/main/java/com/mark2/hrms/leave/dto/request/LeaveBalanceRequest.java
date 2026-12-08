package com.mark2.hrms.leave.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveBalanceRequest {
    @NotNull private UUID employeeId;
    @NotNull private UUID leaveTypeId;
    @NotNull @Min(2000) @Max(2100) private Integer year;
    @DecimalMin("0.00") private BigDecimal allocatedDays;
    @DecimalMin("0.00") private BigDecimal accruedDays;
    @DecimalMin("0.00") private BigDecimal usedDays;
    @DecimalMin("0.00") private BigDecimal pendingDays;
    @DecimalMin("0.00") private BigDecimal carriedForwardDays;
}
