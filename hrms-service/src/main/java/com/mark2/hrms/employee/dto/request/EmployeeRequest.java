package com.mark2.hrms.employee.dto.request;

import com.mark2.hrms.common.enums.EmployeeStatus;
import com.mark2.hrms.common.enums.EmploymentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeRequest {
    private UUID organizationId;
    private UUID authUserId;
    private Boolean autoGenerateCode;
    @Size(max = 40) private String employeeCode;

    @NotBlank @Size(max = 100)
    private String firstName;

    @Size(max = 100) private String lastName;
    @Size(max = 200) private String fullName;

    @NotBlank @Email @Size(max = 150)
    private String workEmail;

    @Size(max = 30) private String phone;
    private EmploymentType employmentType;
    private EmployeeStatus status;

    @NotNull
    private LocalDate joiningDate;

    private LocalDate confirmationDate;
    private LocalDate resignationDate;
    private LocalDate terminationDate;
    private LocalDate lastWorkingDate;
    private String exitReason;

    private UUID branchId;
    private UUID departmentId;
    private UUID designationId;
    private UUID reportingManagerId;
    private UUID defaultShiftId;

    @Size(max = 20) private String pan;
    @Size(max = 4) private String aadhaarLast4;
    @Size(max = 30) private String uanNumber;
    @Size(max = 30) private String esicNumber;
    @Size(max = 120) private String bankName;
    @Size(max = 40) private String bankAccount;
    @Size(max = 20) private String bankIfsc;
    private Boolean geofenceExempt;
}
