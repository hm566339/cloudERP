package com.mark2.hrms.employee.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeEmergencyContactResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private String contactName;
    private String relationship;
    private String phone;
    private String alternatePhone;
    private Boolean isPrimary;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
