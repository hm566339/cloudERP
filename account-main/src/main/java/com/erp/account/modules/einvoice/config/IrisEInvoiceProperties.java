package com.erp.account.modules.einvoice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Non-secret defaults for IRIS IRP configuration.
 * All platform IRIS credentials and approval state are stored encrypted at rest
 * in the database (platform_irp_provider_config) and managed exclusively by System Admin.
 * No platform credentials are loaded from YAML.
 */
@Data
@Component
@ConfigurationProperties(prefix = "erp.einvoice.iris")
public class IrisEInvoiceProperties {

    /**
     * Reference name of the security master key environment variable/secret.
     */
    private String securityMasterKeyReference = "ERP_EINVOICE_SECURITY_MASTER_KEY";

    public String defaultPortalBaseUrl(String environment) {
        if ("PRODUCTION".equalsIgnoreCase(environment)) {
            return "";
        }
        return "https://api.sandbox.portal.irisirp.com";
    }

    public String defaultCoreBaseUrl(String environment) {
        if ("PRODUCTION".equalsIgnoreCase(environment)) {
            return "";
        }
        return "https://api.sandbox.core.irisirp.com";
    }
}
