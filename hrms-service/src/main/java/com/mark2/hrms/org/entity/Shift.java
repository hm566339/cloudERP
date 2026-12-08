package com.mark2.hrms.org.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Table(name = "shifts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shift extends TenantBaseEntity {

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "grace_minutes", nullable = false)
    @Builder.Default
    private Integer graceMinutes = 15;

    @Column(name = "half_day_hours", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal halfDayHours = new BigDecimal("4.00");

    @Column(name = "full_day_hours", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal fullDayHours = new BigDecimal("8.00");

    @Column(name = "break_minutes", nullable = false)
    @Builder.Default
    private Integer breakMinutes = 60;

    @Column(name = "weekly_off_days", nullable = false, length = 60)
    @Builder.Default
    private String weeklyOffDays = "SUNDAY";

    @Column(name = "is_night_shift", nullable = false)
    @Builder.Default
    private Boolean isNightShift = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
