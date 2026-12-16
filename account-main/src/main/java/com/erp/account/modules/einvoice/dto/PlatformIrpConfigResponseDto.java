package com.erp.account.modules.einvoice.dto;

import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Read-only System Admin DTO for Platform IRIS configuration.
 * Never contains plaintext credentials—only configured booleans and masked values.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformIrpConfigResponseDto {
    private UUID id;
    private EInvoiceProviderType provider;
    private String environment;
    private String portalBaseUrl;
    private String coreBaseUrl;
    private boolean hasPortalId;
    private String maskedPortalId;
    private boolean hasPortalUsername;
    private String maskedPortalUsername;
    private boolean hasPortalPassword;
    private boolean hasCoreClientId;
    private String maskedCoreClientId;
    private boolean hasCoreClientSecret;
    private boolean configured;
    private PlatformApprovalStatus approvalStatus;
    private String approvalReference;
    private String approvedByName;
    private LocalDateTime approvedAt;
    private boolean isActive;
    private LocalDateTime updatedAt;
}
