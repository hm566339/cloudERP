package com.mark2.hrms.leave.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeavePolicyRequest {
    private Boolean autoGenerateCode;
    @Size(max = 30) private String code;
    @NotBlank @Size(max = 120) private String name;
    @Size(max = 30) private String accrualFrequency;
    private Boolean allowNegativeBalance;
    private Boolean sandwichRuleEnabled;
    private Boolean isDefault;
    private Boolean isActive;
}
