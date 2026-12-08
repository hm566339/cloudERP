package com.mark2.hrms.leave.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveTypeResponse {
    private UUID id;
    private UUID companyId;
    private UUID leavePolicyId;
    private String code;
    private String name;
    private BigDecimal annualQuota;
    private BigDecimal carryForwardLimit;
    private Boolean encashmentAllowed;
    private Boolean isPaid;
    private Boolean requiresApproval;
    private Integer maxConsecutiveDays;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
