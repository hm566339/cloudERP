package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.common.enums.PunchType;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.org.entity.Branch;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendance_punches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendancePunch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "attendance_record_id")
    private UUID attendanceRecordId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "attendance_record_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private AttendanceRecord attendanceRecord;

    @Column(name = "branch_id")
    private UUID branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch branch;

    @Column(name = "punch_time", nullable = false)
    private OffsetDateTime punchTime;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "punch_type", nullable = false, columnDefinition = "punch_type_enum")
    @Builder.Default
    private PunchType punchType = PunchType.AUTO;

    @Column(name = "punch_sequence", nullable = false)
    @Builder.Default
    private Integer punchSequence = 1;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "source", nullable = false, columnDefinition = "punch_source_enum")
    private PunchSource source;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "is_duplicate_ignored", nullable = false)
    @Builder.Default
    private Boolean isDuplicateIgnored = false;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "accuracy_meters")
    private Double accuracyMeters;

    @Column(name = "distance_meters")
    private Double distanceMeters;

    @Column(name = "geofence_status", length = 32)
    private String geofenceStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}
