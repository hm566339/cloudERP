package com.mark2.hrms.payroll.dto.response;

import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayslipResponse {
    private UUID id;
    private UUID companyId;
    private UUID payrollItemId;
    private UUID employeeId;
    private String payslipNumber;
    private Integer payrollMonth;
    private Integer payrollYear;
    private String pdfStorageKey;
    private UUID communicationNotificationId;
    private OffsetDateTime generatedAt;
    private OffsetDateTime emailedAt;
}
