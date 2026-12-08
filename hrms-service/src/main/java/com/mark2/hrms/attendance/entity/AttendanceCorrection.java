package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendance_corrections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceCorrection extends TenantBaseEntity {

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

    /** External ref -> workflow-service (workflow_db.workflow_transaction.id) */
    @Column(name = "workflow_transaction_id")
    private UUID workflowTransactionId;

    @Column(name = "workflow_status", length = 40)
    private String workflowStatus;

    @Column(name = "workflow_last_synced_at")
    private OffsetDateTime workflowLastSyncedAt;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "requested_check_in")
    private OffsetDateTime requestedCheckIn;

    @Column(name = "requested_check_out")
    private OffsetDateTime requestedCheckOut;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "requested_status", columnDefinition = "attendance_status_enum")
    private AttendanceStatus requestedStatus;

    @Column(name = "reason", nullable = false, columnDefinition = "text")
    private String reason;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "approval_status_enum")
    @Builder.Default
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;
}
