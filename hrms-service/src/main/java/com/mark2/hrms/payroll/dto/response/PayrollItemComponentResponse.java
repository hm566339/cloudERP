package com.mark2.hrms.payroll.dto.response;

import com.mark2.hrms.common.enums.SalaryComponentType;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollItemComponentResponse {
    private UUID id;
    private UUID companyId;
    private UUID payrollItemId;
    private UUID salaryComponentId;
    private String componentCode;
    private String componentName;
    private SalaryComponentType componentType;
    private BigDecimal amount;
    private OffsetDateTime createdAt;
}
