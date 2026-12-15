package com.mark2.hrms.attendance.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutoCheckInResponse {
    private boolean checkedIn;
    private boolean alreadyCheckedIn;
    private boolean checkedOut;
    private boolean alreadyCheckedOut;
    private UUID punchId;
    private UUID attendanceRecordId;
    private UUID employeeId;
    private LocalDate attendanceDate;
    private OffsetDateTime checkInTime;
    private OffsetDateTime checkOutTime;
    private String status;
    private String reason;
    private Double distanceMeters;
    private Integer allowedRadiusMeters;
    private String geofenceStatus;
    private UUID branchId;
}
