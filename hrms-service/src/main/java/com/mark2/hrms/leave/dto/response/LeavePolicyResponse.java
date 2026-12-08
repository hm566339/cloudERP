package com.mark2.hrms.leave.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeavePolicyResponse {
    private UUID id;
    private UUID companyId;
    private String code;
    private String name;
    private String accrualFrequency;
    private Boolean allowNegativeBalance;
    private Boolean sandwichRuleEnabled;
    private Boolean isDefault;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
