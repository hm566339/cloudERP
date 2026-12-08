package com.mark2.hrms.attendance.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeBiometricMappingResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private UUID deviceId;
    private String biometricUserId;
    private String cardNumber;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
