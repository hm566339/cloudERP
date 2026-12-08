package com.mark2.hrms.employee.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeEmergencyContactRequest {
    @NotNull private UUID employeeId;
    @NotBlank @Size(max = 120) private String contactName;
    @NotBlank @Size(max = 60) private String relationship;
    @NotBlank @Size(max = 30) private String phone;
    @Size(max = 30) private String alternatePhone;
    private Boolean isPrimary;
}
