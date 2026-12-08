package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.enums.PostingType;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.integration.accounting.AccountServiceClient;
import com.mark2.hrms.integration.outbox.HrmsOutboxPollerService;
import com.mark2.hrms.payroll.dto.response.PayrollAccountingPostingResponse;
import com.mark2.hrms.payroll.entity.PayrollAccountingPosting;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollAccountingPostingMapper;
import com.mark2.hrms.payroll.repository.PayrollAccountingPostingRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollAccountingOrchestrator {

    private final PayrollRunRepository payrollRunRepository;
    private final PayrollAccountingPostingRepository postingRepository;
    private final PayrollAccountingPostingMapper postingMapper;
    private final HrmsOutboxPollerService outboxPollerService;
    private final AccountServiceClient accountServiceClient;
    private final ObjectMapper objectMapper;

    @Transactional
    public PayrollAccountingPostingResponse queueOriginalPosting(UUID payrollRunId, String currencyCode) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollRun run = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(payrollRunId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + payrollRunId));

        if (run.getStatus() != PayrollRunStatus.APPROVED && run.getStatus() != PayrollRunStatus.PAID) {
            throw new BusinessRuleException("Payroll run must be APPROVED or PAID before posting to accounting");
        }

        BigDecimal totalAmount = run.getTotalGross().add(run.getTotalEmployerContributions());
        if (totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("Payroll run total must be positive to post to accounting");
        }

        String idempotencyKey = "payroll-orig:" + run.getId() + ":v" + run.getCalculationVersion();
        if (postingRepository.existsByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)) {
            throw new ConflictException("Accounting posting already exists for idempotencyKey: " + idempotencyKey);
        }

        String correlationId = run.getCorrelationId() != null ? run.getCorrelationId() : UUID.randomUUID().toString();
        String currency = (currencyCode != null && !currencyCode.isBlank()) ? currencyCode : "INR";

        PayrollAccountingPosting posting = postingRepository.save(PayrollAccountingPosting.builder()
                .companyId(companyId)
                .payrollRunId(run.getId())
                .postingType(PostingType.ORIGINAL)
                .idempotencyKey(idempotencyKey)
                .correlationId(correlationId)
                .currencyCode(currency)
                .totalDebit(totalAmount)
                .totalCredit(totalAmount)
                .status(IntegrationSyncStatus.PENDING)
                .build());

        run.setAccountingStatus(IntegrationSyncStatus.PENDING);
        payrollRunRepository.save(run);

        outboxPollerService.enqueueEvent(
                companyId,
                "PAYROLL_ACCOUNTING_POSTING",
                posting.getId(),
                HrmsOutboxPollerService.EVENT_PAYROLL_ACCOUNTING_POST,
                idempotencyKey,
                correlationId,
                objectMapper.valueToTree(Map.of(
                        "postingId", posting.getId(),
                        "payrollRunId", run.getId(),
                        "postingType", PostingType.ORIGINAL.name()
                ))
        );

        return postingMapper.toResponse(posting);
    }

    @Transactional
    public PayrollAccountingPostingResponse queueReversalPosting(UUID originalPostingId, String reason) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollAccountingPosting original = postingRepository.findByIdAndCompanyId(originalPostingId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accounting posting not found: " + originalPostingId));

        if (original.getPostingType() == PostingType.REVERSAL) {
            throw new BusinessRuleException("Cannot reverse a REVERSAL posting");
        }
        if (original.getStatus() != IntegrationSyncStatus.SYNCED) {
            throw new BusinessRuleException("Only SYNCED postings can be reversed");
        }
        if (postingRepository.existsByCompanyIdAndReversalOfPostingIdAndPostingType(
                companyId, originalPostingId, PostingType.REVERSAL)) {
            throw new ConflictException("Reversal already exists for posting: " + originalPostingId);
        }

        String idempotencyKey = "payroll-rev:" + original.getId();
        if (postingRepository.existsByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)) {
            throw new ConflictException("Reversal posting already exists for idempotencyKey: " + idempotencyKey);
        }

        String correlationId = UUID.randomUUID().toString();
        PayrollAccountingPosting reversal = postingRepository.save(PayrollAccountingPosting.builder()
                .companyId(companyId)
                .payrollRunId(original.getPayrollRunId())
                .postingType(PostingType.REVERSAL)
                .reversalOfPostingId(original.getId())
                .idempotencyKey(idempotencyKey)
                .correlationId(correlationId)
                .currencyCode(original.getCurrencyCode())
                .totalDebit(original.getTotalDebit())
                .totalCredit(original.getTotalCredit())
                .status(IntegrationSyncStatus.PENDING)
                .build());

        payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(original.getPayrollRunId(), companyId)
                .ifPresent(run -> {
                    run.setAccountingStatus(IntegrationSyncStatus.PENDING);
                    payrollRunRepository.save(run);
                });

        outboxPollerService.enqueueEvent(
                companyId,
                "PAYROLL_ACCOUNTING_POSTING",
                reversal.getId(),
                HrmsOutboxPollerService.EVENT_PAYROLL_ACCOUNTING_POST,
                idempotencyKey,
                correlationId,
                objectMapper.valueToTree(Map.of(
                        "postingId", reversal.getId(),
                        "reversalOfPostingId", original.getId(),
                        "reason", reason != null ? reason : "Payroll posting reversal"
                ))
        );

        return postingMapper.toResponse(reversal);
    }

    @Transactional
    public void dispatchPosting(UUID postingId, UUID companyId) {
        PayrollAccountingPosting posting = postingRepository.findByIdAndCompanyId(postingId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accounting posting not found: " + postingId));

        if (posting.getStatus() == IntegrationSyncStatus.SYNCED) {
            return;
        }

        PayrollRun run = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(posting.getPayrollRunId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + posting.getPayrollRunId()));

        posting.setAttemptCount(posting.getAttemptCount() + 1);
        posting.setLastAttemptAt(OffsetDateTime.now());

        try {
            String eventType = switch (posting.getPostingType()) {
                case ORIGINAL -> "PAYROLL_ORIGINAL";
                case REVERSAL -> "PAYROLL_REVERSAL";
                case ADJUSTMENT -> "PAYROLL_ADJUSTMENT";
            };
            String refNo = String.format("HR-PR-%d-%02d-%d",
                    run.getPayrollYear(), run.getPayrollMonth(), run.getRunNumber());

            UUID reversalTarget = null;
            if (posting.getPostingType() == PostingType.REVERSAL && posting.getReversalOfPostingId() != null) {
                reversalTarget = postingRepository.findByIdAndCompanyId(posting.getReversalOfPostingId(), companyId)
                        .map(PayrollAccountingPosting::getExternalJournalEntryId)
                        .orElse(null);
            }

            AccountServiceClient.AccountJournalResult result = accountServiceClient.postPayrollJournal(
                    AccountServiceClient.AccountJournalCommand.builder()
                            .companyId(companyId)
                            .sourceModule("PAYROLL")
                            .sourceId(posting.getId())
                            .eventType(eventType)
                            .referenceNo(refNo)
                            .voucherDate(run.getPeriodEnd())
                            .narration("Payroll posting " + posting.getPostingType() + " for " + refNo)
                            .currencyCode(posting.getCurrencyCode())
                            .idempotencyKey(posting.getIdempotencyKey())
                            .reversalOfJournalEntryId(reversalTarget)
                            .totalDebit(posting.getTotalDebit())
                            .totalCredit(posting.getTotalCredit())
                            .correlationId(posting.getCorrelationId())
                            .build()
            );

            if (posting.getPostingType() == PostingType.REVERSAL) {
                posting.setExternalReversalJournalEntryId(result.getJournalEntryId());
                run.setAccountingStatus(IntegrationSyncStatus.REVERSED);
            } else {
                posting.setExternalJournalEntryId(result.getJournalEntryId());
                run.setAccountingStatus(IntegrationSyncStatus.SYNCED);
            }
            posting.setResponseReference(result.getVoucherNumber());
            posting.setStatus(IntegrationSyncStatus.SYNCED);
            posting.setPostedAt(OffsetDateTime.now());
            posting.setLastErrorMessage(null);

            postingRepository.save(posting);
            payrollRunRepository.save(run);
            log.info("Payroll accounting posting synced: postingId={}, runId={}, type={}, voucher={}, journalId={}",
                    posting.getId(), run.getId(), posting.getPostingType(), result.getVoucherNumber(), result.getJournalEntryId());
        } catch (Exception ex) {
            posting.setStatus(IntegrationSyncStatus.FAILED);
            posting.setLastErrorMessage(ex.getMessage());
            postingRepository.save(posting);

            run.setAccountingStatus(IntegrationSyncStatus.FAILED);
            payrollRunRepository.save(run);
            throw ex;
        }
    }
}
