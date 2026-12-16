package com.erp.account.modules.einvoice.dto;

import lombok.Builder;
import lombok.ToString;
import lombok.Value;

/**
 * Internal runtime-only decrypted platform IRIS configuration.
 * NEVER serialize to HTTP responses or logs.
 */
@Value
@Builder
@ToString(exclude = {"portalId", "portalUsername", "portalPassword", "coreClientId", "coreClientSecret"})
public class PlatformIrpResolvedConfig {
    String environment;
    String portalBaseUrl;
    String coreBaseUrl;
    String portalId;
    String portalUsername;
    String portalPassword;
    String coreClientId;
    String coreClientSecret;
}
