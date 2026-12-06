package com.erp.crm.modules.setting.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemCrmSyncSummaryDto {
    private int syncedCompaniesCount;
    private int rulesSeededCount;
}
