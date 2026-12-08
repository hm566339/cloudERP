package com.mark2.hrms.attendance.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeFaceProfileRequest {
    @NotNull private UUID employeeId;
    @NotEmpty private List<Double> embedding;
    @Size(max = 30) private String embeddingVersion;
    private BigDecimal qualityScore;
    @NotNull private Boolean livenessVerified;
    @NotNull private Boolean consentGiven;
}
