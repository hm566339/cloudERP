package com.mark2.hrms.leave.dto.request;

import com.mark2.hrms.common.enums.HolidayType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HolidayRequest {
    private UUID branchId;
    @NotNull private LocalDate holidayDate;
    @NotBlank @Size(max = 150) private String name;
    private HolidayType holidayType;
    private String description;
    private Boolean isActive;
}
