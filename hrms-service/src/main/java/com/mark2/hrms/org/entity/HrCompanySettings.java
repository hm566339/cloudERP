package com.mark2.hrms.org.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "hr_company_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HrCompanySettings {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /** External ref -> ERP_System (sso.company.id) */
    @Column(name = "company_id", nullable = false, unique = true)
    private UUID companyId;

    @Column(name = "employee_id_prefix", nullable = false, length = 20)
    @Builder.Default
    private String employeeIdPrefix = "EMP";

    @Column(name = "employee_id_seq", nullable = false)
    @Builder.Default
    private Integer employeeIdSeq = 1;

    @Column(name = "default_shift_id")
    private UUID defaultShiftId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "default_shift_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Shift defaultShift;

    @Column(name = "working_days_per_month", nullable = false)
    @Builder.Default
    private Integer workingDaysPerMonth = 30;

    @Column(name = "payroll_cutoff_day", nullable = false)
    @Builder.Default
    private Integer payrollCutoffDay = 25;

    @Column(name = "face_recognition_threshold", nullable = false, precision = 5, scale = 4)
    @Builder.Default
    private BigDecimal faceRecognitionThreshold = new BigDecimal("0.6200");

    @Column(name = "liveness_required", nullable = false)
    @Builder.Default
    private Boolean livenessRequired = true;

    @Column(name = "duplicate_punch_window_minutes", nullable = false)
    @Builder.Default
    private Integer duplicatePunchWindowMinutes = 5;

    @Column(name = "geofencing_enabled", nullable = false)
    @Builder.Default
    private Boolean geofencingEnabled = false;

    @Column(name = "default_geofence_radius_meters", nullable = false)
    @Builder.Default
    private Integer defaultGeofenceRadiusMeters = 150;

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
