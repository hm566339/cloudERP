package com.erp.workflow.automation.dto.request;

import com.erp.workflow.automation.enums.AutomationCredentialType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCredentialRefRequest {

    private UUID companyId;

    @NotBlank(message = "Credential name is required")
    private String credentialName;

    @NotNull(message = "Credential type is required")
    private AutomationCredentialType credentialType;

    @NotBlank(message = "Key reference is required")
    private String keyReference;

    private String description;
}
