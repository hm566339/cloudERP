package com.mark2.hrms.leave.dto.request;

import com.mark2.hrms.common.enums.LeaveLedgerTxType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaveLedgerEntryRequest {
    @NotNull private UUID leaveBalanceId;
    private UUID leaveApplicationId;
    @NotNull private LeaveLedgerTxType txType;
    @NotNull private LocalDate txDate;
    @NotNull private BigDecimal daysDelta;
    @NotNull private BigDecimal balanceAfter;
    @NotBlank @Size(max = 200) private String reason;
    @NotBlank @Size(max = 128) private String idempotencyKey;
}
