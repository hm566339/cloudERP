package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "employee_face_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeFaceProfile extends TenantBaseEntity {

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "employee_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Employee employee;

    @Column(name = "embedding_encrypted", nullable = false, columnDefinition = "text")
    private String embeddingEncrypted;

    @Column(name = "embedding_version", nullable = false, length = 30)
    @Builder.Default
    private String embeddingVersion = "v1";

    @Column(name = "template_hash", nullable = false, length = 64)
    private String templateHash;

    @Column(name = "quality_score", precision = 5, scale = 4)
    private BigDecimal qualityScore;

    @Column(name = "liveness_verified", nullable = false)
    @Builder.Default
    private Boolean livenessVerified = false;

    @Column(name = "consent_given", nullable = false)
    @Builder.Default
    private Boolean consentGiven = false;

    @Column(name = "consent_timestamp")
    private OffsetDateTime consentTimestamp;

    @Column(name = "consent_withdrawn_at")
    private OffsetDateTime consentWithdrawnAt;

    @Column(name = "revoked_by")
    private UUID revokedBy;

    @Column(name = "revocation_reason", columnDefinition = "text")
    private String revocationReason;

    @Column(name = "enrolled_by")
    private UUID enrolledBy;

    @Column(name = "enrolled_at", nullable = false)
    private OffsetDateTime enrolledAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Override
    protected void onCreate() {
        super.onCreate();
        if (enrolledAt == null) enrolledAt = OffsetDateTime.now();
    }
}
