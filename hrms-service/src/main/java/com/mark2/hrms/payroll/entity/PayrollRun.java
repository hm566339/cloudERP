package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.enums.PayrollRunType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollRun extends TenantBaseEntity {

    @Column(name = "payroll_month", nullable = false)
    private Integer payrollMonth;

    @Column(name = "payroll_year", nullable = false)
    private Integer payrollYear;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "run_type", nullable = false, columnDefinition = "payroll_run_type_enum")
    @Builder.Default
    private PayrollRunType runType = PayrollRunType.REGULAR;

    @Column(name = "run_number", nullable = false)
    @Builder.Default
    private Integer runNumber = 1;

    @Column(name = "calculation_version", nullable = false)
    @Builder.Default
    private Integer calculationVersion = 1;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "total_employees", nullable = false)
    @Builder.Default
    private Integer totalEmployees = 0;

    @Column(name = "total_gross", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalGross = BigDecimal.ZERO;

    @Column(name = "total_employer_contributions", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalEmployerContributions = BigDecimal.ZERO;

    @Column(name = "total_deductions", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(name = "total_net", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalNet = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "payroll_run_status_enum")
    @Builder.Default
    private PayrollRunStatus status = PayrollRunStatus.DRAFT;

    /** External ref -> workflow-service (workflow_db.workflow_transaction.id) */
    @Column(name = "workflow_transaction_id")
    private UUID workflowTransactionId;

    @Column(name = "workflow_status", length = 40)
    private String workflowStatus;

    @Column(name = "workflow_last_synced_at")
    private OffsetDateTime workflowLastSyncedAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "accounting_status", nullable = false, columnDefinition = "integration_sync_status_enum")
    @Builder.Default
    private IntegrationSyncStatus accountingStatus = IntegrationSyncStatus.NOT_STARTED;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "processed_by")
    private UUID processedBy;

    @Column(name = "processed_at")
    private OffsetDateTime processedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "notes", columnDefinition = "text")
    private String notes;
}
