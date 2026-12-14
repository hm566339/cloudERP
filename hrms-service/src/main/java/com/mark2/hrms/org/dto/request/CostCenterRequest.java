package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CostCenterRequest {
    private Boolean autoGenerateCode;

    @Size(max = 30)
    private String code;

    @NotBlank
    @Size(max = 150)
    private String name;

    private String description;
    private Boolean isActive;
}
