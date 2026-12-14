package com.mark2.hrms.org.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ShiftRequest {
    private Boolean autoGenerateCode;

    @Size(max = 30)
    private String code;

    @NotBlank @Size(max = 120)
    private String name;

    @NotNull
    private LocalTime startTime;

    @NotNull
    private LocalTime endTime;

    @PositiveOrZero
    private Integer graceMinutes;

    @Positive
    private BigDecimal halfDayHours;

    @Positive
    private BigDecimal fullDayHours;

    @PositiveOrZero
    private Integer breakMinutes;

    @Size(max = 60)
    private String weeklyOffDays;

    private Boolean isNightShift;
    private Boolean isActive;
}
