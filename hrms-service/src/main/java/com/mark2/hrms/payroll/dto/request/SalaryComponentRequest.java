package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.SalaryComponentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryComponentRequest {
    private Boolean autoGenerateCode;
    @Size(max = 40) private String code;
    @NotBlank @Size(max = 120) private String name;
    @NotNull private SalaryComponentType componentType;
    private Boolean isTaxable;
    private Boolean isProRata;
    private UUID accountGlCodeId;
    private Boolean isActive;
}
