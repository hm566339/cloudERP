package com.mark2.hrms.payroll.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryStructureComponentResponse {
    private UUID id;
    private UUID companyId;
    private UUID salaryStructureId;
    private UUID salaryComponentId;
    private String calculationMode;
    private BigDecimal percentage;
    private BigDecimal fixedAmount;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
