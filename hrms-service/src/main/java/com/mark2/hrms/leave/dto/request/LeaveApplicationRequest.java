package com.mark2.hrms.leave.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveApplicationRequest {
    @NotNull private UUID employeeId;
    @NotNull private UUID leaveTypeId;
    @NotNull private LocalDate fromDate;
    @NotNull private LocalDate toDate;
    @NotNull @DecimalMin("0.50") private BigDecimal totalDays;
    private Boolean isHalfDay;
    @Size(max = 20) private String halfDaySession;
    @NotBlank private String reason;
}
