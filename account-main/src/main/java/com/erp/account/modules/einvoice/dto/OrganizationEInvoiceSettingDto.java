package com.erp.account.modules.einvoice.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationEInvoiceSettingDto {

    private UUID id;
    private UUID organizationId;
    @Builder.Default
    private boolean einvoiceEnabled = false;
    private Long version;
    private UUID updatedBy;
    private String updatedByName;
    private LocalDateTime updatedAt;
}
