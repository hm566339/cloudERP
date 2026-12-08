package com.mark2.hrms.leave.dto.response;

import com.mark2.hrms.common.enums.HolidayType;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HolidayResponse {
    private UUID id;
    private UUID companyId;
    private UUID branchId;
    private LocalDate holidayDate;
    private String name;
    private HolidayType holidayType;
    private String description;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
