package com.mark2.hrms.integration.dto.request;

import com.mark2.hrms.common.enums.PostingType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountingJournalRequest {
    @NotNull private UUID payrollRunId;
    @NotNull private PostingType postingType;
    private UUID reversalOfPostingId;
    @NotBlank @Size(max = 10) private String currencyCode;
    @NotNull @DecimalMin("0.00") private BigDecimal totalDebit;
    @NotNull @DecimalMin("0.00") private BigDecimal totalCredit;
    @NotBlank @Size(max = 128) private String idempotencyKey;
    @Size(max = 64) private String correlationId;
    private JsonNode journalLinesPayload;
}
