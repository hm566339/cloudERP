package com.mark2.hrms.org.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrCompanySettingsResponse {
    private UUID id;
    private UUID companyId;
    private String employeeIdPrefix;
    private Integer employeeIdSeq;
    private UUID defaultShiftId;
    private Integer workingDaysPerMonth;
    private Integer payrollCutoffDay;
    private BigDecimal faceRecognitionThreshold;
    private Boolean livenessRequired;
    private Integer duplicatePunchWindowMinutes;
    private Boolean geofencingEnabled;
    private Integer defaultGeofenceRadiusMeters;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
