package com.mark2.hrms.leave.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveBalanceResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private UUID leaveTypeId;
    private Integer year;
    private BigDecimal allocatedDays;
    private BigDecimal accruedDays;
    private BigDecimal usedDays;
    private BigDecimal pendingDays;
    private BigDecimal carriedForwardDays;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
