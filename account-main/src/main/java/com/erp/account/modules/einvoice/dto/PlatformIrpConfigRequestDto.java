package com.erp.account.modules.einvoice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"portalId", "portalUsername", "portalPassword", "coreClientId", "coreClientSecret"})
public class PlatformIrpConfigRequestDto {
    private String portalBaseUrl;
    private String coreBaseUrl;
    private String portalId;
    private String portalUsername;
    private String portalPassword;
    private String coreClientId;
    private String coreClientSecret;
    private Boolean isActive;
}
