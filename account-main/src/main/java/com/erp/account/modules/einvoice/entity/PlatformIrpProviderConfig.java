package com.erp.account.modules.einvoice.entity;

import com.erp.account.modules.common.entity.BaseEntity;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "platform_irp_provider_config", uniqueConstraints = {
        @UniqueConstraint(name = "uq_platform_irp_provider_env", columnNames = {"provider", "environment"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {
        "encryptedPortalId",
        "encryptedPortalUsername",
        "encryptedPortalPassword",
        "encryptedCoreClientId",
        "encryptedCoreClientSecret"
})
public class PlatformIrpProviderConfig extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 50)
    @Builder.Default
    private EInvoiceProviderType provider = EInvoiceProviderType.IRIS_IRP;

    @Column(name = "environment", nullable = false, length = 20)
    private String environment;

    @Column(name = "portal_base_url", nullable = false, length = 500)
    private String portalBaseUrl;

    @Column(name = "core_base_url", nullable = false, length = 500)
    private String coreBaseUrl;

    @Column(name = "encrypted_portal_id", columnDefinition = "TEXT")
    private String encryptedPortalId;

    @Column(name = "encrypted_portal_username", columnDefinition = "TEXT")
    private String encryptedPortalUsername;

    @Column(name = "encrypted_portal_password", columnDefinition = "TEXT")
    private String encryptedPortalPassword;

    @Column(name = "encrypted_core_client_id", columnDefinition = "TEXT")
    private String encryptedCoreClientId;

    @Column(name = "encrypted_core_client_secret", columnDefinition = "TEXT")
    private String encryptedCoreClientSecret;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    @Builder.Default
    private PlatformApprovalStatus approvalStatus = PlatformApprovalStatus.NOT_CONFIGURED;

    @Column(name = "approval_reference", length = 255)
    private String approvalReference;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_by_name", length = 255)
    private String approvedByName;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
