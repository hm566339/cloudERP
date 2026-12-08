package com.mark2.hrms.ess.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrRequestRequest {
    @NotNull private UUID employeeId;
    @NotBlank @Size(max = 50) private String requestType;
    @NotBlank @Size(max = 200) private String subject;
    @NotBlank private String description;
    private String resolutionNotes;
}
