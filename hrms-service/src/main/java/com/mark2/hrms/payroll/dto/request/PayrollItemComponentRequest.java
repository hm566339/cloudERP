package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.SalaryComponentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollItemComponentRequest {
    @NotNull private UUID payrollItemId;
    private UUID salaryComponentId;
    @NotBlank @Size(max = 40) private String componentCode;
    @NotBlank @Size(max = 120) private String componentName;
    @NotNull private SalaryComponentType componentType;
    @NotNull private BigDecimal amount;
}
