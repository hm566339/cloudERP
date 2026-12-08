package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AttendanceCorrectionRequest {
    @NotNull private UUID employeeId;
    private UUID attendanceRecordId;
    @NotNull private LocalDate attendanceDate;
    private OffsetDateTime requestedCheckIn;
    private OffsetDateTime requestedCheckOut;
    private AttendanceStatus requestedStatus;
    @NotBlank private String reason;
}
