package com.erp.account.modules.einvoice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IrisReadinessDto {
    private String environment;
    private boolean configured;
    private boolean integratorApproved;
    private boolean readyForOnboarding;
    private String statusCode;
    private String message;
    private List<String> missingConfigurationFields;
    private String securityMasterKeyReference;
}
