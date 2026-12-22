package com.erp.auth_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevokePermissionRequest {

    @NotBlank(message = "featureCode is required")
    private String featureCode;

    @NotBlank(message = "action is required")
    @jakarta.validation.constraints.Pattern(
        regexp = "(?i)^(READ|CREATE|UPDATE|WRITE|DELETE|APPROVE|REJECT|RETURN|DELEGATE|CANCEL|ACTIVATE|DEACTIVATE|EXPORT|MANAGE|SUBMIT_APPROVAL|SUBMIT|POST|REVERSE|COMPLETE|CONSUME|RESERVE|RELEASE|ASSIGN|MERGE|CONVERT|IMPORT|ONBOARD|CLOSE|CONVERT_ORDER|SEND|EXECUTE)$",
        message = "Action must be a supported permission action"
    )
    private String action;

    private String reason;
}
