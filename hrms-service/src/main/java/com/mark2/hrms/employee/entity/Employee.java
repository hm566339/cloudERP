package com.mark2.hrms.employee.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.EmployeeStatus;
import com.mark2.hrms.common.enums.EmploymentType;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.entity.Department;
import com.mark2.hrms.org.entity.Designation;
import com.mark2.hrms.org.entity.Shift;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "employees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Employee extends TenantBaseEntity {

    /** External ref -> ERP_System (sso.organization.id) */
    @Column(name = "organization_id")
    private UUID organizationId;

    /** External ref -> ERP_System (sso."user".id); nullable when employee has no ERP login yet */
    @Column(name = "auth_user_id")
    private UUID authUserId;

    @Column(name = "employee_code", nullable = false, length = 40)
    private String employeeCode;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(name = "work_email", nullable = false, length = 150)
    private String workEmail;

    @Column(name = "phone", length = 30)
    private String phone;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "employment_type", nullable = false, columnDefinition = "employment_type_enum")
    @Builder.Default
    private EmploymentType employmentType = EmploymentType.FULL_TIME;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "employee_status_enum")
    @Builder.Default
    private EmployeeStatus status = EmployeeStatus.ACTIVE;

    @Column(name = "joining_date", nullable = false)
    private LocalDate joiningDate;

    @Column(name = "confirmation_date")
    private LocalDate confirmationDate;

    @Column(name = "resignation_date")
    private LocalDate resignationDate;

    @Column(name = "termination_date")
    private LocalDate terminationDate;

    @Column(name = "last_working_date")
    private LocalDate lastWorkingDate;

    @Column(name = "exit_reason", columnDefinition = "text")
    private String exitReason;

    @Column(name = "branch_id")
    private UUID branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch branch;

    @Column(name = "department_id")
    private UUID departmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "department_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Department department;

    @Column(name = "designation_id")
    private UUID designationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "designation_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Designation designation;

    @Column(name = "reporting_manager_id")
    private UUID reportingManagerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "reporting_manager_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee reportingManager;

    @Column(name = "default_shift_id")
    private UUID defaultShiftId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "default_shift_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Shift defaultShift;

    @Column(name = "pan_encrypted", columnDefinition = "text")
    private String panEncrypted;

    @Column(name = "aadhaar_last4", length = 4)
    private String aadhaarLast4;

    @Column(name = "uan_number", length = 30)
    private String uanNumber;

    @Column(name = "esic_number", length = 30)
    private String esicNumber;

    @Column(name = "bank_name", length = 120)
    private String bankName;

    @Column(name = "bank_account_encrypted", columnDefinition = "text")
    private String bankAccountEncrypted;

    @Column(name = "bank_ifsc", length = 20)
    private String bankIfsc;

    @Column(name = "geofence_exempt", nullable = false)
    @Builder.Default
    private Boolean geofenceExempt = false;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;
}
