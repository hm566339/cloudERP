package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.StatutoryRuleType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StatutoryRuleConfigRequest {
    @NotNull private StatutoryRuleType ruleType;
    @Size(max = 10) private String stateCode;
    @NotNull private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    @NotNull private JsonNode ruleConfigJson;
    private Boolean isActive;
}
