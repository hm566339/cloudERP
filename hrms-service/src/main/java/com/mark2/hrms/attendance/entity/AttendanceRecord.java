package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.entity.Shift;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendance_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceRecord extends TenantBaseEntity {

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "branch_id")
    private UUID branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch branch;

    @Column(name = "shift_id")
    private UUID shiftId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "shift_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Shift shift;

    @Column(name = "shift_start_at")
    private OffsetDateTime shiftStartAt;

    @Column(name = "shift_end_at")
    private OffsetDateTime shiftEndAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "attendance_status_enum")
    @Builder.Default
    private AttendanceStatus status = AttendanceStatus.PRESENT;

    @Column(name = "check_in_time")
    private OffsetDateTime checkInTime;

    @Column(name = "check_out_time")
    private OffsetDateTime checkOutTime;

    @Column(name = "total_punch_count", nullable = false)
    @Builder.Default
    private Integer totalPunchCount = 0;

    @Column(name = "is_missing_punch", nullable = false)
    @Builder.Default
    private Boolean isMissingPunch = false;

    @Column(name = "working_hours", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal workingHours = BigDecimal.ZERO;

    @Column(name = "overtime_hours", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal overtimeHours = BigDecimal.ZERO;

    @Column(name = "late_minutes", nullable = false)
    @Builder.Default
    private Integer lateMinutes = 0;

    @Column(name = "early_departure_minutes", nullable = false)
    @Builder.Default
    private Integer earlyDepartureMinutes = 0;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "check_in_source", columnDefinition = "punch_source_enum")
    private PunchSource checkInSource;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "check_out_source", columnDefinition = "punch_source_enum")
    private PunchSource checkOutSource;

    @Column(name = "is_locked", nullable = false)
    @Builder.Default
    private Boolean isLocked = false;

    @Column(name = "remarks", columnDefinition = "text")
    private String remarks;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;
}
