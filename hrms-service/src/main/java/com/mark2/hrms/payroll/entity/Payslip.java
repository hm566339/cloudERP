package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payslips")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payslip {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "payroll_item_id", nullable = false)
    private UUID payrollItemId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "payroll_item_id", referencedColumnName = "id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "employee_id", insertable = false, updatable = false)
    })
    private PayrollItem payrollItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "payslip_number", nullable = false, length = 60)
    private String payslipNumber;

    @Column(name = "payroll_month", nullable = false)
    private Integer payrollMonth;

    @Column(name = "payroll_year", nullable = false)
    private Integer payrollYear;

    @Column(name = "pdf_storage_key", length = 255)
    private String pdfStorageKey;

    /** External ref -> communication-service (communication_db.notification_request.id) */
    @Column(name = "communication_notification_id")
    private UUID communicationNotificationId;

    @Column(name = "generated_at", nullable = false)
    private OffsetDateTime generatedAt;

    @Column(name = "emailed_at")
    private OffsetDateTime emailedAt;

    @PrePersist
    protected void onCreate() {
        if (generatedAt == null) generatedAt = OffsetDateTime.now();
    }
}
