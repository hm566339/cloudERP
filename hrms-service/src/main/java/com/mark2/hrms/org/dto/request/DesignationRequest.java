package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DesignationRequest {
    private UUID departmentId;

    private Boolean autoGenerateCode;

    @Size(max = 30)
    private String code;

    @NotBlank @Size(max = 150)
    private String title;

    @Min(1)
    private Integer gradeLevel;

    private String description;
    private Boolean isActive;
}
