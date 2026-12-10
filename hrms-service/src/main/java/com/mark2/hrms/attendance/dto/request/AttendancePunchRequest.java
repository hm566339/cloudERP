package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.common.enums.PunchType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AttendancePunchRequest {
    @NotNull private UUID employeeId;
    private UUID branchId;
    @NotNull private OffsetDateTime punchTime;
    private PunchType punchType;
    @NotNull private PunchSource source;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    private Double latitude;
    private Double longitude;
    private Double accuracyMeters;
}
