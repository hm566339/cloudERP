package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.DeviceStatus;
import com.mark2.hrms.org.entity.Branch;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "face_recognition_cameras")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FaceRecognitionCamera extends TenantBaseEntity {

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch branch;

    @Column(name = "camera_code", nullable = false, length = 60)
    private String cameraCode;

    @Column(name = "camera_name", nullable = false, length = 150)
    private String cameraName;

    @Column(name = "location_label", length = 150)
    private String locationLabel;

    @Column(name = "camera_type", nullable = false, length = 40)
    @Builder.Default
    private String cameraType = "ENTRY_KIOSK";

    @Column(name = "device_secret_encrypted", columnDefinition = "text")
    private String deviceSecretEncrypted;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "device_status_enum")
    @Builder.Default
    private DeviceStatus status = DeviceStatus.ONLINE;

    @Column(name = "last_heartbeat_at")
    private OffsetDateTime lastHeartbeatAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
