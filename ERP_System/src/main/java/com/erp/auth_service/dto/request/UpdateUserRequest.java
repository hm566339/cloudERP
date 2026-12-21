package com.erp.auth_service.dto.request;

import com.erp.auth_service.utility.AccountStatus;
import com.erp.auth_service.utility.Status;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UpdateUserRequest {

    @Size(max = 100, message = "Employee ID must not exceed 100 characters")
    private String empId;

    @NotBlank(message = "Username is required")
    @Size(min = 2, max = 100, message = "Username must be between 2 and 100 characters")
    @Pattern(
            regexp = "^[a-zA-Z0-9._@-]+$",
            message = "Username can only contain letters, numbers, dots, underscores, hyphens, and @"
    )
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    private AccountStatus accountStatus;

    private Status emailStatus;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

}
