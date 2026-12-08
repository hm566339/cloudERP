package com.mark2.hrms.attendance.dto.response;

import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.common.enums.AttendanceStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AttendanceCorrectionResponse {
    private UUID id;
    private UUID companyId;
    private UUID employeeId;
    private UUID attendanceRecordId;
    private UUID workflowTransactionId;
    private String workflowStatus;
    private OffsetDateTime workflowLastSyncedAt;
    private LocalDate attendanceDate;
    private OffsetDateTime requestedCheckIn;
    private OffsetDateTime requestedCheckOut;
    private AttendanceStatus requestedStatus;
    private String reason;
    private ApprovalStatus status;
    private UUID approvedBy;
    private OffsetDateTime approvedAt;
    private String rejectionReason;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
