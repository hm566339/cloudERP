package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "fnf_settlements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FnfSettlement {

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

    @Column(name = "payroll_run_id")
    private UUID payrollRunId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "payroll_run_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private PayrollRun payrollRun;

    @Column(name = "exit_date", nullable = false)
    private LocalDate exitDate;

    @Column(name = "leave_encashment_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal leaveEncashmentDays = BigDecimal.ZERO;

    @Column(name = "leave_encashment_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal leaveEncashmentAmount = BigDecimal.ZERO;

    @Column(name = "gratuity_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal gratuityAmount = BigDecimal.ZERO;

    @Column(name = "notice_recovery_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal noticeRecoveryAmount = BigDecimal.ZERO;

    @Column(name = "loan_recovery_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal loanRecoveryAmount = BigDecimal.ZERO;

    @Column(name = "net_settlement_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal netSettlementAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "approval_status_enum")
    @Builder.Default
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
