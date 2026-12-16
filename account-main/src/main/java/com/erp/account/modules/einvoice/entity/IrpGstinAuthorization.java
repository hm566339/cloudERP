package com.erp.account.modules.einvoice.entity;

import com.erp.account.modules.common.entity.BaseEntity;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.IrpAuthorizationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "irp_gstin_authorization", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_irp_auth_company_gstin_provider_env",
                columnNames = {"company_id", "gst_registration_id", "provider", "environment"}
        )
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"encryptedIrpApiPassword"})
public class IrpGstinAuthorization extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "gst_registration_id", nullable = false)
    private UUID gstRegistrationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 50)
    @Builder.Default
    private EInvoiceProviderType provider = EInvoiceProviderType.IRIS_IRP;

    @Column(name = "environment", nullable = false, length = 20)
    @Builder.Default
    private String environment = "SANDBOX";

    @Enumerated(EnumType.STRING)
    @Column(name = "authorization_status", nullable = false, length = 30)
    @Builder.Default
    private IrpAuthorizationStatus authorizationStatus = IrpAuthorizationStatus.NOT_STARTED;

    @Column(name = "irp_api_username", length = 100)
    private String irpApiUsername;

    @Column(name = "encrypted_irp_api_password", columnDefinition = "TEXT")
    private String encryptedIrpApiPassword;

    @Column(name = "api_access_enabled", nullable = false)
    @Builder.Default
    private Boolean apiAccessEnabled = false;

    @Column(name = "authorized_at")
    private LocalDateTime authorizedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_otp_sent_at")
    private LocalDateTime lastOtpSentAt;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "last_error_code", length = 50)
    private String lastErrorCode;

    @Column(name = "last_error_message", columnDefinition = "TEXT")
    private String lastErrorMessage;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
