package com.mark2.hrms.employee.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeProfileRequest {
    @NotNull private UUID employeeId;
    @Email @Size(max = 150) private String personalEmail;
    private LocalDate dateOfBirth;
    @Size(max = 20) private String gender;
    @Size(max = 30) private String maritalStatus;
    @Size(max = 10) private String bloodGroup;
    @Size(max = 60) private String nationality;
    private JsonNode currentAddressJson;
    private JsonNode permanentAddressJson;
    private String profilePhotoUrl;
}
