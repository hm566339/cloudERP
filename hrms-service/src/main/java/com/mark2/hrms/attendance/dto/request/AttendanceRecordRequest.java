package com.mark2.hrms.attendance.dto.request;

import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.common.enums.PunchSource;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AttendanceRecordRequest {
    @NotNull private UUID employeeId;
    @NotNull private LocalDate attendanceDate;
    private UUID branchId;
    private UUID shiftId;
    private OffsetDateTime shiftStartAt;
    private OffsetDateTime shiftEndAt;
    @NotNull private AttendanceStatus status;
    private OffsetDateTime checkInTime;
    private OffsetDateTime checkOutTime;
    @PositiveOrZero private BigDecimal workingHours;
    @PositiveOrZero private BigDecimal overtimeHours;
    private PunchSource checkInSource;
    private PunchSource checkOutSource;
    private String remarks;
}
