package com.mark2.hrms.payroll.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayslipRequest {
    @NotNull private UUID payrollItemId;
    @NotNull private UUID employeeId;
    private Boolean autoGenerateCode;
    @Size(max = 60) private String payslipNumber;
    @NotNull @Min(1) @Max(12) private Integer payrollMonth;
    @NotNull @Min(2000) @Max(2100) private Integer payrollYear;
    @Size(max = 255) private String pdfStorageKey;
    private UUID communicationNotificationId;
}
