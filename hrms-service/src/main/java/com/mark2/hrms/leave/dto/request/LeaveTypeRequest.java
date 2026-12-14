package com.mark2.hrms.leave.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveTypeRequest {
    private UUID leavePolicyId;
    private Boolean autoGenerateCode;
    @Size(max = 30) private String code;
    @NotBlank @Size(max = 100) private String name;
    @DecimalMin("0.00") private BigDecimal annualQuota;
    @DecimalMin("0.00") private BigDecimal carryForwardLimit;
    private Boolean encashmentAllowed;
    private Boolean isPaid;
    private Boolean requiresApproval;
    @Min(1) private Integer maxConsecutiveDays;
    private Boolean isActive;
}
