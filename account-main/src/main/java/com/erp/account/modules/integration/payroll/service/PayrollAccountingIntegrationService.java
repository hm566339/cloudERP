package com.erp.account.modules.integration.payroll.service;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.modules.accounting.service.AccountingPostingService;
import com.erp.account.modules.accountingperiod.entity.AccountingPeriod;
import com.erp.account.modules.accountingperiod.repository.AccountingPeriodRepository;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.fiscalyear.entity.FiscalYear;
import com.erp.account.modules.fiscalyear.repository.FiscalYearRepository;
import com.erp.account.modules.gljournal.dto.request.GlJournalEntryRequest;
import com.erp.account.modules.gljournal.dto.request.GlJournalLineRequest;
import com.erp.account.modules.gljournal.entity.GlJournalEntry;
import com.erp.account.modules.gljournal.enums.SourceModule;
import com.erp.account.modules.gljournal.repository.GlJournalEntryRepository;
import com.erp.account.modules.integration.payroll.dto.PayrollJournalRequest;
import com.erp.account.modules.integration.payroll.dto.PayrollJournalResponse;
import com.erp.account.modules.ledger.entity.ChartOfAccount;
import com.erp.account.modules.ledger.repository.ChartOfAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PayrollAccountingIntegrationService {

    private final CompanyRepository companyRepository;
    private final FiscalYearRepository fiscalYearRepository;
    private final AccountingPeriodRepository accountingPeriodRepository;
    private final GlJournalEntryRepository journalRepository;
    private final AccountingPostingService accountingPostingService;
    private final ChartOfAccountRepository chartOfAccountRepository;

    @Transactional
    public PayrollJournalResponse post(PayrollJournalRequest request) {
        validateContract(request);
        SourceModule sourceModule = SourceModule.PAYROLL;

        Company company = companyRepository.findByIdForUpdate(request.getCompanyId())
                .orElseThrow(() -> new BadRequestException("Company not found", "COMPANY_NOT_FOUND"));

        GlJournalEntry existing = journalRepository
                .findFirstByCompanyIdAndSourceModuleAndIdempotencyKeyAndIsDeletedFalse(
                        request.getCompanyId(), sourceModule, request.getIdempotencyKey())
                .orElse(null);
        if (existing != null) {
            return toResponse(existing);
        }

        FiscalYear fiscalYear = fiscalYearRepository.findByCompanyId(company.getId()).stream()
                .filter(year -> contains(year.getStartDate(), year.getEndDate(), request.getVoucherDate()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No fiscal year for voucher date", "FISCAL_YEAR_NOT_FOUND"));

        AccountingPeriod period = accountingPeriodRepository
                .findByCompanyIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        company.getId(), request.getVoucherDate(), request.getVoucherDate())
                .stream().findFirst()
                .orElseThrow(() -> new BadRequestException("No accounting period for voucher date", "ACCOUNTING_PERIOD_NOT_FOUND"));

        List<GlJournalLineRequest> journalLines = buildJournalLines(request);

        GlJournalEntryRequest journalRequest = GlJournalEntryRequest.builder()
                .voucherDate(request.getVoucherDate())
                .referenceNo(request.getReferenceNo())
                .narration(request.getNarration())
                .journalLines(journalLines)
                .sourceModule(sourceModule)
                .sourceId(request.getSourceId())
                .eventType(request.getEventType())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        GlJournalEntry saved = accountingPostingService.postJournalEntry(
                journalRequest, company, fiscalYear, period, request.getVoucherDate(), null);
        return toResponse(saved);
    }

    private List<GlJournalLineRequest> buildJournalLines(PayrollJournalRequest request) {
        if (request.getLines() != null && !request.getLines().isEmpty()) {
            List<GlJournalLineRequest> result = new ArrayList<>();
            BigDecimal sumDebit = BigDecimal.ZERO;
            BigDecimal sumCredit = BigDecimal.ZERO;

            for (PayrollJournalRequest.LineItem item : request.getLines()) {
                UUID accountId = item.getAccountId();
                if (accountId == null && StringUtils.hasText(item.getAccountName())) {
                    accountId = resolveAccountByName(request.getCompanyId(), item.getAccountName()).getId();
                }
                if (accountId == null) {
                    throw new BadRequestException("Journal line must specify accountId or accountName", "PAYROLL_ACCOUNT_MISSING");
                }
                BigDecimal dr = item.getDebitAmount() != null ? item.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal cr = item.getCreditAmount() != null ? item.getCreditAmount() : BigDecimal.ZERO;
                sumDebit = sumDebit.add(dr);
                sumCredit = sumCredit.add(cr);

                result.add(GlJournalLineRequest.builder()
                        .accountId(accountId)
                        .debitAmount(dr)
                        .creditAmount(cr)
                        .currencyCode(request.getCurrencyCode())
                        .exchangeRate(BigDecimal.ONE)
                        .lineDescription(item.getDescription() != null ? item.getDescription() : request.getEventType())
                        .build());
            }

            if (sumDebit.compareTo(sumCredit) != 0 || sumDebit.compareTo(request.getTotalDebit()) != 0) {
                throw new BadRequestException("Payroll journal lines are unbalanced", "UNBALANCED_PAYROLL_JOURNAL");
            }
            return result;
        }

        boolean isReversal = "PAYROLL_REVERSAL".equalsIgnoreCase(request.getEventType());
        ChartOfAccount salaryExpense = resolveAccountByName(request.getCompanyId(), "Salary Expense");
        ChartOfAccount payrollPayable = resolveAccountByName(request.getCompanyId(), "Payroll Payable");

        ChartOfAccount debitAcct = isReversal ? payrollPayable : salaryExpense;
        ChartOfAccount creditAcct = isReversal ? salaryExpense : payrollPayable;

        return List.of(
                GlJournalLineRequest.builder()
                        .accountId(debitAcct.getId())
                        .debitAmount(request.getTotalDebit())
                        .creditAmount(BigDecimal.ZERO)
                        .currencyCode(request.getCurrencyCode())
                        .exchangeRate(BigDecimal.ONE)
                        .lineDescription(request.getEventType())
                        .build(),
                GlJournalLineRequest.builder()
                        .accountId(creditAcct.getId())
                        .debitAmount(BigDecimal.ZERO)
                        .creditAmount(request.getTotalCredit())
                        .currencyCode(request.getCurrencyCode())
                        .exchangeRate(BigDecimal.ONE)
                        .lineDescription(request.getEventType())
                        .build()
        );
    }

    private ChartOfAccount resolveAccountByName(UUID companyId, String name) {
        return chartOfAccountRepository.findByCompanyIdAndAccountNameIgnoreCaseAndIsDeletedFalse(companyId, name)
                .orElseThrow(() -> new BadRequestException(
                        "Payroll account mapping is missing: " + name, "PAYROLL_ACCOUNT_MAPPING_MISSING"));
    }

    private void validateContract(PayrollJournalRequest request) {
        if (request.getSourceModule() != SourceModule.PAYROLL) {
            throw new BadRequestException("sourceModule must be PAYROLL", "INVALID_SOURCE_MODULE");
        }
        if (request.getTotalDebit().compareTo(request.getTotalCredit()) != 0
                || request.getTotalDebit().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Payroll journal must have balanced positive debit and credit totals", "UNBALANCED_PAYROLL_JOURNAL");
        }
        if (!"PAYROLL_ORIGINAL".equalsIgnoreCase(request.getEventType())
                && !"PAYROLL_REVERSAL".equalsIgnoreCase(request.getEventType())
                && !"PAYROLL_ADJUSTMENT".equalsIgnoreCase(request.getEventType())) {
            throw new BadRequestException("Unsupported payroll accounting event: " + request.getEventType(), "INVALID_EVENT_TYPE");
        }
    }

    private boolean contains(LocalDate start, LocalDate end, LocalDate value) {
        return start != null && end != null && !value.isBefore(start) && !value.isAfter(end);
    }

    private PayrollJournalResponse toResponse(GlJournalEntry entry) {
        return PayrollJournalResponse.builder()
                .journalEntryId(entry.getId())
                .status("SUCCESS")
                .postingStatus(entry.getStatus())
                .sourceModule(entry.getSourceModule() == null ? null : entry.getSourceModule().name())
                .sourceId(entry.getSourceId())
                .eventType(entry.getEventType())
                .idempotencyKey(entry.getIdempotencyKey())
                .voucherNumber(entry.getVoucherNo())
                .totalDebit(entry.getTotalDebit())
                .totalCredit(entry.getTotalCredit())
                .createdAt(entry.getCreatedAt())
                .postedAt(entry.getPostedAt())
                .build();
    }
}
