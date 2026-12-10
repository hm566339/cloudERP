package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HrCompanySettingsRequest {
    @Size(max = 20) private String employeeIdPrefix;
    @Min(1) private Integer employeeIdSeq;
    private UUID defaultShiftId;
    @Min(1) @Max(31) private Integer workingDaysPerMonth;
    @Min(1) @Max(31) private Integer payrollCutoffDay;
    @DecimalMin("0.1000") private BigDecimal faceRecognitionThreshold;
    private Boolean livenessRequired;
    @PositiveOrZero private Integer duplicatePunchWindowMinutes;
    private Boolean geofencingEnabled;
    @Min(10) private Integer defaultGeofenceRadiusMeters;
}
