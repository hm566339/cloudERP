package com.erp.account.modules.integration.payroll.dto;

import com.erp.account.modules.gljournal.enums.SourceModule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class PayrollJournalRequest {
    @NotNull private UUID companyId;
    @NotNull private SourceModule sourceModule;
    @NotNull private UUID sourceId;
    @NotBlank private String eventType; // PAYROLL_ORIGINAL, PAYROLL_REVERSAL, PAYROLL_ADJUSTMENT
    private String referenceNo;
    @NotNull @PastOrPresent private LocalDate voucherDate;
    @NotBlank private String narration;
    @NotBlank private String currencyCode;
    @NotBlank private String idempotencyKey;
    private UUID reversalOfJournalEntryId;
    @NotNull @DecimalMin(value = "0.00") private BigDecimal totalDebit;
    @NotNull @DecimalMin(value = "0.00") private BigDecimal totalCredit;
    @Valid private List<LineItem> lines;

    @Data
    public static class LineItem {
        private UUID accountId;
        private String accountName;
        private BigDecimal debitAmount;
        private BigDecimal creditAmount;
        private String description;
    }
}
