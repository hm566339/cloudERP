package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.common.enums.OutboxStatus;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.enums.PostingType;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.integration.accounting.AccountServiceClient;
import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import com.mark2.hrms.integration.outbox.HrmsOutboxPollerService;
import com.mark2.hrms.integration.repository.HrmsOutboxEventRepository;
import com.mark2.hrms.payroll.dto.response.PayrollAccountingPostingResponse;
import com.mark2.hrms.payroll.entity.PayrollAccountingPosting;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollAccountingPostingMapper;
import com.mark2.hrms.payroll.repository.PayrollAccountingPostingRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayrollAccountingIntegrationTest {

    @Mock private PayrollRunRepository payrollRunRepository;
    @Mock private PayrollAccountingPostingRepository postingRepository;
    @Mock private PayrollAccountingPostingMapper postingMapper;
    @Mock private HrmsOutboxEventRepository outboxEventRepository;
    @Mock private AccountServiceClient accountServiceClient;

    private HrmsOutboxPollerService outboxPollerService;
    private PayrollAccountingOrchestrator orchestrator;
    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);
        outboxPollerService = new HrmsOutboxPollerService(outboxEventRepository, null, null);
        ReflectionTestUtils.setField(outboxPollerService, "batchSize", 25);
        ReflectionTestUtils.setField(outboxPollerService, "maxRetries", 3);

        orchestrator = new PayrollAccountingOrchestrator(
                payrollRunRepository,
                postingRepository,
                postingMapper,
                outboxPollerService,
                accountServiceClient,
                new ObjectMapper()
        );
        ReflectionTestUtils.setField(outboxPollerService, "accountingOrchestrator", orchestrator);
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void originalPosting_queuesBalancedPostingAndDispatchesToAccountMain() {
        UUID runId = UUID.randomUUID();
        UUID postingId = UUID.randomUUID();
        UUID glEntryId = UUID.randomUUID();

        PayrollRun run = PayrollRun.builder()
                .payrollMonth(12)
                .payrollYear(2026)
                .runNumber(1)
                .calculationVersion(1)
                .periodStart(LocalDate.of(2026, 12, 1))
                .periodEnd(LocalDate.of(2026, 12, 31))
                .totalGross(new BigDecimal("100000.00"))
                .totalEmployerContributions(new BigDecimal("12000.00"))
                .status(PayrollRunStatus.APPROVED)
                .accountingStatus(IntegrationSyncStatus.NOT_STARTED)
                .build();
        run.setId(runId);
        run.setCompanyId(companyId);

        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId)).thenReturn(Optional.of(run));
        when(postingRepository.existsByCompanyIdAndIdempotencyKey(eq(companyId), anyString())).thenReturn(false);
        when(postingRepository.save(any(PayrollAccountingPosting.class))).thenAnswer(inv -> {
            PayrollAccountingPosting p = inv.getArgument(0);
            if (p.getId() == null) p.setId(postingId);
            return p;
        });
        when(outboxEventRepository.findByCompanyIdAndIdempotencyKey(eq(companyId), anyString())).thenReturn(Optional.empty());
        when(outboxEventRepository.save(any(HrmsOutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(postingMapper.toResponse(any(PayrollAccountingPosting.class))).thenAnswer(inv -> {
            PayrollAccountingPosting p = inv.getArgument(0);
            return PayrollAccountingPostingResponse.builder()
                    .id(p.getId())
                    .totalDebit(p.getTotalDebit())
                    .totalCredit(p.getTotalCredit())
                    .postingType(p.getPostingType())
                    .status(p.getStatus())
                    .build();
        });

        PayrollAccountingPostingResponse queued = orchestrator.queueOriginalPosting(runId, "INR");
        assertThat(queued.getTotalDebit()).isEqualByComparingTo("112000.00");
        assertThat(queued.getTotalCredit()).isEqualByComparingTo("112000.00");
        assertThat(run.getAccountingStatus()).isEqualTo(IntegrationSyncStatus.PENDING);

        PayrollAccountingPosting savedPosting = PayrollAccountingPosting.builder()
                .id(postingId)
                .companyId(companyId)
                .payrollRunId(runId)
                .postingType(PostingType.ORIGINAL)
                .idempotencyKey("payroll-orig:" + runId + ":v1")
                .currencyCode("INR")
                .totalDebit(new BigDecimal("112000.00"))
                .totalCredit(new BigDecimal("112000.00"))
                .status(IntegrationSyncStatus.PENDING)
                .attemptCount(0)
                .build();

        when(postingRepository.findByIdAndCompanyId(postingId, companyId)).thenReturn(Optional.of(savedPosting));
        when(accountServiceClient.postPayrollJournal(any())).thenReturn(
                new AccountServiceClient.AccountJournalResult(glEntryId, "SUCCESS", "JV-2026-001",
                        new BigDecimal("112000.00"), new BigDecimal("112000.00"), null)
        );

        orchestrator.dispatchPosting(postingId, companyId);

        assertThat(savedPosting.getStatus()).isEqualTo(IntegrationSyncStatus.SYNCED);
        assertThat(savedPosting.getExternalJournalEntryId()).isEqualTo(glEntryId);
        assertThat(run.getAccountingStatus()).isEqualTo(IntegrationSyncStatus.SYNCED);
    }

    @Test
    void duplicateOriginalPosting_throwsConflictException() {
        UUID runId = UUID.randomUUID();
        PayrollRun run = PayrollRun.builder()
                .calculationVersion(1)
                .totalGross(new BigDecimal("50000.00"))
                .totalEmployerContributions(BigDecimal.ZERO)
                .status(PayrollRunStatus.APPROVED)
                .build();
        run.setId(runId);
        run.setCompanyId(companyId);

        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId)).thenReturn(Optional.of(run));
        when(postingRepository.existsByCompanyIdAndIdempotencyKey(companyId, "payroll-orig:" + runId + ":v1"))
                .thenReturn(true);

        assertThatThrownBy(() -> orchestrator.queueOriginalPosting(runId, "INR"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("idempotencyKey");
    }

    @Test
    void duplicateReversal_isRejected() {
        UUID originalId = UUID.randomUUID();
        PayrollAccountingPosting original = PayrollAccountingPosting.builder()
                .id(originalId)
                .companyId(companyId)
                .payrollRunId(UUID.randomUUID())
                .postingType(PostingType.ORIGINAL)
                .status(IntegrationSyncStatus.SYNCED)
                .build();

        when(postingRepository.findByIdAndCompanyId(originalId, companyId)).thenReturn(Optional.of(original));
        when(postingRepository.existsByCompanyIdAndReversalOfPostingIdAndPostingType(
                companyId, originalId, PostingType.REVERSAL)).thenReturn(true);

        assertThatThrownBy(() -> orchestrator.queueReversalPosting(originalId, "Correction"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Reversal already exists");
    }

    @Test
    void outboxPoller_retriesWithBackoffAndMovesToDeadLetterAfterMaxRetries() {
        UUID postingId = UUID.randomUUID();
        HrmsOutboxEvent event = HrmsOutboxEvent.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .aggregateType("PAYROLL_ACCOUNTING_POSTING")
                .aggregateId(postingId)
                .eventType(HrmsOutboxPollerService.EVENT_PAYROLL_ACCOUNTING_POST)
                .idempotencyKey("idem-retry-1")
                .status(OutboxStatus.PENDING)
                .retryCount(2)
                .build();

        when(outboxEventRepository.claimPendingEvents(25)).thenReturn(List.of(event));
        when(postingRepository.findByIdAndCompanyId(postingId, companyId))
                .thenThrow(new RuntimeException("account-main unavailable"));

        outboxPollerService.pollAndDispatch();

        assertThat(event.getRetryCount()).isEqualTo(3);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
        assertThat(event.getErrorMessage()).contains("account-main unavailable");
    }
}
