package com.mark2.hrms.employee.entity;

import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.entity.Department;
import com.mark2.hrms.org.entity.Designation;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "employee_employment_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeEmploymentHistory {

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

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "from_branch_id")
    private UUID fromBranchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "from_branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch fromBranch;

    @Column(name = "to_branch_id")
    private UUID toBranchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "to_branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch toBranch;

    @Column(name = "from_department_id")
    private UUID fromDepartmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "from_department_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Department fromDepartment;

    @Column(name = "to_department_id")
    private UUID toDepartmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "to_department_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Department toDepartment;

    @Column(name = "from_designation_id")
    private UUID fromDesignationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "from_designation_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Designation fromDesignation;

    @Column(name = "to_designation_id")
    private UUID toDesignationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "to_designation_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Designation toDesignation;

    @Column(name = "remarks", columnDefinition = "text")
    private String remarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}
