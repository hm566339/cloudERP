package com.mark2.hrms.workforce.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkforceAllocationRequest {
    @NotNull private UUID employeeId;
    private UUID branchId;
    private UUID shiftId;
    private UUID workCenterId;
    private UUID manufacturingOperationId;
    private UUID manufacturingOrderId;
    @NotNull private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Boolean isActive;
}
