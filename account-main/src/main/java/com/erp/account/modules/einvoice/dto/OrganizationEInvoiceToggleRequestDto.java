package com.erp.account.modules.einvoice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationEInvoiceToggleRequestDto {

    @NotNull(message = "enabled flag is required")
    private Boolean enabled;

    private String reason;
}
