package com.mark2.hrms.leave.dto.response;

import com.mark2.hrms.common.enums.LeaveLedgerTxType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveLedgerEntryResponse {
    private UUID id;
    private UUID companyId;
    private UUID leaveBalanceId;
    private UUID leaveApplicationId;
    private LeaveLedgerTxType txType;
    private LocalDate txDate;
    private BigDecimal daysDelta;
    private BigDecimal balanceAfter;
    private String reason;
    private String idempotencyKey;
    private UUID createdBy;
    private OffsetDateTime createdAt;
}
