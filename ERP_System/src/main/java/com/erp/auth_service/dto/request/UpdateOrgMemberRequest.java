package com.erp.auth_service.dto.request;

import com.erp.auth_service.utility.MemberType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOrgMemberRequest {

    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    private String empId;

    private String employeeId;

    @Size(min = 2, max = 100, message = "Username must be between 2 and 100 characters")
    private String username;

    @Email(message = "Invalid email format")
    private String email;

    private MemberType memberType;

    private String membershipStatus;

    private String status;

    private UUID defaultCompanyId;

    private Boolean clearDefaultCompany;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public String getEffectiveEmployeeId() {
        if (empId != null) {
            return empId;
        }
        return employeeId;
    }

    public boolean hasEmployeeIdUpdate() {
        return empId != null || employeeId != null;
    }

    public String getEffectiveStatus() {
        if (membershipStatus != null && !membershipStatus.isBlank()) {
            return membershipStatus;
        }
        if (status != null && !status.isBlank()) {
            return status;
        }
        return null;
    }
}
