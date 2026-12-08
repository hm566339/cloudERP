package com.mark2.hrms.attendance.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeBiometricMappingRequest {
    @NotNull private UUID employeeId;
    private UUID deviceId;
    @NotBlank @Size(max = 80) private String biometricUserId;
    @Size(max = 80) private String cardNumber;
    private Boolean isActive;
}
