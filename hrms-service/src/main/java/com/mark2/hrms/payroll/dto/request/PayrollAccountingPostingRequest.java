package com.mark2.hrms.payroll.dto.request;

import com.mark2.hrms.common.enums.PostingType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PayrollAccountingPostingRequest {
    @NotNull private UUID payrollRunId;
    private PostingType postingType;
    private UUID reversalOfPostingId;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
    @Size(max = 64) private String requestPayloadHash;
    @Size(max = 10) private String currencyCode;
    @NotNull @DecimalMin("0.00") private BigDecimal totalDebit;
    @NotNull @DecimalMin("0.00") private BigDecimal totalCredit;
}
