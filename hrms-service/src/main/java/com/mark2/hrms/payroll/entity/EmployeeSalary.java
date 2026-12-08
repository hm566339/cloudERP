package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "employee_salaries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeSalary extends TenantBaseEntity {

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "salary_structure_id")
    private UUID salaryStructureId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "salary_structure_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private SalaryStructure salaryStructure;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "ctc_monthly", nullable = false, precision = 14, scale = 2)
    private BigDecimal ctcMonthly;

    @Column(name = "pf_applicable", nullable = false)
    @Builder.Default
    private Boolean pfApplicable = true;

    @Column(name = "esi_applicable", nullable = false)
    @Builder.Default
    private Boolean esiApplicable = true;

    @Column(name = "pt_applicable", nullable = false)
    @Builder.Default
    private Boolean ptApplicable = true;

    @Column(name = "lwf_applicable", nullable = false)
    @Builder.Default
    private Boolean lwfApplicable = true;

    @Column(name = "tds_regime", nullable = false, length = 20)
    @Builder.Default
    private String tdsRegime = "NEW";

    @Column(name = "tds_monthly_override", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal tdsMonthlyOverride = BigDecimal.ZERO;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    @Column(name = "revision_reason", columnDefinition = "text")
    private String revisionReason;

    @Column(name = "created_by")
    private UUID createdBy;
}
