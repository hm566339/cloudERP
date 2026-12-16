package com.erp.account.modules.einvoice.dto;

import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformIrpApprovalRequestDto {

    @NotNull(message = "Approval status is required")
    private PlatformApprovalStatus approvalStatus;

    private String approvalReference;

    private boolean verifiedApprovalRecordConfirmed;

    private String remarks;
}
