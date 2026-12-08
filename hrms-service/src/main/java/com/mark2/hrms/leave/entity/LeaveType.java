package com.mark2.hrms.leave.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "leave_types")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveType extends TenantBaseEntity {

    @Column(name = "leave_policy_id")
    private UUID leavePolicyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "leave_policy_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private LeavePolicy leavePolicy;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "annual_quota", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal annualQuota = new BigDecimal("12.00");

    @Column(name = "carry_forward_limit", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal carryForwardLimit = BigDecimal.ZERO;

    @Column(name = "encashment_allowed", nullable = false)
    @Builder.Default
    private Boolean encashmentAllowed = false;

    @Column(name = "is_paid", nullable = false)
    @Builder.Default
    private Boolean isPaid = true;

    @Column(name = "requires_approval", nullable = false)
    @Builder.Default
    private Boolean requiresApproval = true;

    @Column(name = "max_consecutive_days")
    @Builder.Default
    private Integer maxConsecutiveDays = 30;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
