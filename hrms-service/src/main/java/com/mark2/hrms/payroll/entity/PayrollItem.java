package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.PaymentStatus;
import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollItem extends TenantBaseEntity {

    @Column(name = "payroll_run_id", nullable = false)
    private UUID payrollRunId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "payroll_run_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private PayrollRun payrollRun;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "salary_revision_id")
    private UUID salaryRevisionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "salary_revision_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private EmployeeSalary salaryRevision;

    @Column(name = "fnf_settlement_id")
    private UUID fnfSettlementId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "fnf_settlement_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private FnfSettlement fnfSettlement;

    @Column(name = "calculation_version", nullable = false)
    @Builder.Default
    private Integer calculationVersion = 1;

    @Column(name = "working_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal workingDays = new BigDecimal("30.00");

    @Column(name = "present_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal presentDays = BigDecimal.ZERO;

    @Column(name = "absent_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal absentDays = BigDecimal.ZERO;

    @Column(name = "paid_leave_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal paidLeaveDays = BigDecimal.ZERO;

    @Column(name = "lwp_days", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal lwpDays = BigDecimal.ZERO;

    @Column(name = "overtime_hours", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal overtimeHours = BigDecimal.ZERO;

    @Column(name = "arrears_pay", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal arrearsPay = BigDecimal.ZERO;

    @Column(name = "gross_earnings", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal grossEarnings = BigDecimal.ZERO;

    @Column(name = "pf_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal pfDeduction = BigDecimal.ZERO;

    @Column(name = "employer_pf_contribution", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal employerPfContribution = BigDecimal.ZERO;

    @Column(name = "esi_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal esiDeduction = BigDecimal.ZERO;

    @Column(name = "employer_esi_contribution", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal employerEsiContribution = BigDecimal.ZERO;

    @Column(name = "pt_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal ptDeduction = BigDecimal.ZERO;

    @Column(name = "tds_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal tdsDeduction = BigDecimal.ZERO;

    @Column(name = "lwf_employee_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal lwfEmployeeDeduction = BigDecimal.ZERO;

    @Column(name = "lwf_employer_contribution", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal lwfEmployerContribution = BigDecimal.ZERO;

    @Column(name = "gratuity_accrual", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal gratuityAccrual = BigDecimal.ZERO;

    @Column(name = "lwp_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal lwpDeduction = BigDecimal.ZERO;

    @Column(name = "advance_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal advanceDeduction = BigDecimal.ZERO;

    @Column(name = "loan_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal loanDeduction = BigDecimal.ZERO;

    @Column(name = "other_deductions", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal otherDeductions = BigDecimal.ZERO;

    @Column(name = "total_deductions", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(name = "net_pay", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal netPay = BigDecimal.ZERO;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "calculation_inputs_json", columnDefinition = "jsonb")
    private JsonNode calculationInputsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "salary_snapshot_json", columnDefinition = "jsonb")
    private JsonNode salarySnapshotJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "statutory_snapshot_json", columnDefinition = "jsonb")
    private JsonNode statutorySnapshotJson;

    @Column(name = "salary_snapshot_hash", length = 64)
    private String salarySnapshotHash;

    @Column(name = "statutory_snapshot_hash", length = 64)
    private String statutorySnapshotHash;

    @Column(name = "calculated_at")
    private OffsetDateTime calculatedAt;

    @Column(name = "finalized_at")
    private OffsetDateTime finalizedAt;

    @Column(name = "is_on_hold", nullable = false)
    @Builder.Default
    private Boolean isOnHold = false;

    @Column(name = "hold_reason", columnDefinition = "text")
    private String holdReason;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "payment_status", nullable = false, columnDefinition = "payment_status_enum")
    @Builder.Default
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "bank_reference", length = 120)
    private String bankReference;
}
