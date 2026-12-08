package com.mark2.hrms.payroll.dto.response;

import com.mark2.hrms.common.enums.SalaryComponentType;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryComponentResponse {
    private UUID id;
    private UUID companyId;
    private String code;
    private String name;
    private SalaryComponentType componentType;
    private Boolean isTaxable;
    private Boolean isProRata;
    private UUID accountGlCodeId;
    private Boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
