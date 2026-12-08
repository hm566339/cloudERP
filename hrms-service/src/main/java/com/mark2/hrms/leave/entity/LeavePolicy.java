package com.mark2.hrms.leave.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "leave_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeavePolicy extends TenantBaseEntity {

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "accrual_frequency", nullable = false, length = 30)
    @Builder.Default
    private String accrualFrequency = "ANNUAL";

    @Column(name = "allow_negative_balance", nullable = false)
    @Builder.Default
    private Boolean allowNegativeBalance = false;

    @Column(name = "sandwich_rule_enabled", nullable = false)
    @Builder.Default
    private Boolean sandwichRuleEnabled = false;

    @Column(name = "is_default", nullable = false)
    @Builder.Default
    private Boolean isDefault = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
