package com.mark2.hrms.employee.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeDocumentRequest {
    @NotNull private UUID employeeId;
    @NotBlank @Size(max = 60) private String documentType;
    @NotBlank @Size(max = 150) private String title;
    @NotBlank @Size(max = 255) private String fileName;
    @NotBlank @Size(max = 255) private String storageKey;
    @Size(max = 120) private String contentType;
    @PositiveOrZero private Long fileSize;
    private LocalDate expiryDate;
    private String notes;
}
