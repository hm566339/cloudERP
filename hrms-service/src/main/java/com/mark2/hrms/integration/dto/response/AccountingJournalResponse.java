package com.mark2.hrms.integration.dto.response;

import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.common.enums.PostingType;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountingJournalResponse {
    private UUID payrollRunId;
    private PostingType postingType;
    private UUID externalJournalEntryId;
    private UUID externalReversalJournalEntryId;
    private String responseReference;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private IntegrationSyncStatus status;
    private String correlationId;
    private String errorMessage;
    private OffsetDateTime postedAt;
}
