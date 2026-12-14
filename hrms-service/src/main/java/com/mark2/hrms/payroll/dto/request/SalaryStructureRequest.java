package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryStructureRequest {
    private Boolean autoGenerateCode;
    @Size(max = 40) private String code;
    @NotBlank @Size(max = 150) private String name;
    private String description;
    @DecimalMin("0.00") private BigDecimal overtimeMultiplier;
    private Boolean isDefault;
    private Boolean isActive;
}
