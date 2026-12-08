package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryStructureComponentRequest {
    @NotNull private UUID salaryStructureId;
    @NotNull private UUID salaryComponentId;
    @Size(max = 30) private String calculationMode;
    @DecimalMin("0.00") private BigDecimal percentage;
    @DecimalMin("0.00") private BigDecimal fixedAmount;
    @Min(1) private Integer sortOrder;
}
