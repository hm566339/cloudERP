package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.FaceVerificationStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FaceVerificationLogRequest {
    private UUID cameraId;
    private UUID branchId;
    private UUID employeeId;
    private UUID punchId;
    private OffsetDateTime attemptedAt;
    @NotNull private Boolean livenessPassed;
    @DecimalMin("0.0000") @DecimalMax("1.0000") private BigDecimal confidenceScore;
    @NotNull private FaceVerificationStatus verificationStatus;
    private String failureReason;
}
