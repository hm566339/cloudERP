package com.erp.crm.modules.lead.dto.request;

import jakarta.validation.constraints.AssertTrue;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeadAssignRequest {

    private UUID targetUserId;

    private UUID poolId;

    private UUID routingPoolId;

    private String reason;

    public UUID getEffectivePoolId() {
        return poolId != null ? poolId : routingPoolId;
    }

    @AssertTrue(message = "Either Target User ID or Round-Robin Pool ID is required")
    public boolean isTargetOrPoolProvided() {
        return targetUserId != null || poolId != null || routingPoolId != null;
    }
}

