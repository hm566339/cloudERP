package com.mark2.hrms.attendance.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.BiometricConnectionMode;
import com.mark2.hrms.common.enums.DeviceStatus;
import com.mark2.hrms.org.entity.Branch;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "biometric_devices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BiometricDevice extends TenantBaseEntity {

    @Column(name = "branch_id")
    private UUID branchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "branch_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private Branch branch;

    @Column(name = "device_code", nullable = false, length = 60)
    private String deviceCode;

    @Column(name = "device_name", nullable = false, length = 150)
    private String deviceName;

    @Column(name = "manufacturer", length = 80)
    private String manufacturer;

    @Column(name = "model", length = 80)
    private String model;

    @Column(name = "serial_number", length = 100)
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "connection_mode", nullable = false, columnDefinition = "biometric_connection_mode_enum")
    @Builder.Default
    private BiometricConnectionMode connectionMode = BiometricConnectionMode.PUSH_WEBHOOK;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "port")
    private Integer port;

    @Column(name = "api_endpoint", columnDefinition = "text")
    private String apiEndpoint;

    @Column(name = "api_key_encrypted", columnDefinition = "text")
    private String apiKeyEncrypted;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "device_status_enum")
    @Builder.Default
    private DeviceStatus status = DeviceStatus.OFFLINE;

    @Column(name = "last_sync_at")
    private OffsetDateTime lastSyncAt;

    @Column(name = "last_error_message", columnDefinition = "text")
    private String lastErrorMessage;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
