package com.mark2.hrms.integration.workflow;

import com.mark2.hrms.attendance.repository.AttendanceCorrectionRepository;
import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.common.enums.LeaveLedgerTxType;
import com.mark2.hrms.common.enums.OutboxStatus;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.ess.repository.HrRequestRepository;
import com.mark2.hrms.integration.entity.HrmsInboxEvent;
import com.mark2.hrms.integration.notification.HrNotificationService;
import com.mark2.hrms.integration.repository.HrmsInboxEventRepository;
import com.mark2.hrms.integration.workflow.dto.WorkflowCallbackPayload;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.leave.entity.LeaveBalance;
import com.mark2.hrms.leave.entity.LeaveLedgerEntry;
import com.mark2.hrms.leave.repository.LeaveApplicationRepository;
import com.mark2.hrms.leave.repository.LeaveBalanceRepository;
import com.mark2.hrms.leave.repository.LeaveLedgerEntryRepository;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import com.mark2.hrms.payroll.repository.SalaryAdvanceRepository;
import com.mark2.hrms.payroll.service.PayrollCalculationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HrWorkflowIntegrationServiceTest {

    @Mock private WorkflowServiceClient workflowServiceClient;
    @Mock private HrmsInboxEventRepository inboxEventRepository;
    @Mock private LeaveApplicationRepository leaveApplicationRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveLedgerEntryRepository leaveLedgerEntryRepository;
    @Mock private AttendanceCorrectionRepository attendanceCorrectionRepository;
    @Mock private SalaryAdvanceRepository salaryAdvanceRepository;
    @Mock private PayrollRunRepository payrollRunRepository;
    @Mock private HrRequestRepository hrRequestRepository;
    @Mock private HrNotificationService hrNotificationService;
    @Mock private PayrollCalculationService payrollCalculationService;

    private HrWorkflowIntegrationService service;

    @BeforeEach
    void setUp() {
        service = new HrWorkflowIntegrationService(
                workflowServiceClient,
                inboxEventRepository,
                leaveApplicationRepository,
                leaveBalanceRepository,
                leaveLedgerEntryRepository,
                attendanceCorrectionRepository,
                salaryAdvanceRepository,
                payrollRunRepository,
                hrRequestRepository,
                hrNotificationService,
                payrollCalculationService,
                new ObjectMapper()
        );
    }

    @Test
    void leaveApproval_updatesLeaveBalanceAndInsertsIdempotentLedgerEntry() {
        UUID companyId = UUID.randomUUID();
        UUID leaveId = UUID.randomUUID();
        UUID employeeId = UUID.randomUUID();
        UUID leaveTypeId = UUID.randomUUID();
        UUID approverId = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();

        LeaveApplication app = LeaveApplication.builder()
                .employeeId(employeeId)
                .leaveTypeId(leaveTypeId)
                .fromDate(LocalDate.of(2026, 12, 10))
                .toDate(LocalDate.of(2026, 12, 11))
                .totalDays(new BigDecimal("2.00"))
                .reason("Family event")
                .status(ApprovalStatus.PENDING)
                .build();
        app.setId(leaveId);
        app.setCompanyId(companyId);

        LeaveBalance balance = LeaveBalance.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .employeeId(employeeId)
                .leaveTypeId(leaveTypeId)
                .year(2026)
                .allocatedDays(new BigDecimal("12.00"))
                .accruedDays(BigDecimal.ZERO)
                .usedDays(new BigDecimal("1.00"))
                .pendingDays(new BigDecimal("2.00"))
                .carriedForwardDays(BigDecimal.ZERO)
                .build();

        WorkflowCallbackPayload payload = WorkflowCallbackPayload.builder()
                .transactionId(txnId)
                .companyId(companyId)
                .documentType("LEAVE_APPLICATION")
                .documentId(leaveId)
                .eventType("WORKFLOW_APPROVED")
                .status("APPROVED")
                .actionByUserId(approverId)
                .build();

        when(inboxEventRepository.findByCompanyIdAndSourceServiceAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(leaveApplicationRepository.findByIdAndCompanyIdAndIsDeletedFalse(leaveId, companyId))
                .thenReturn(Optional.of(app));
        when(leaveLedgerEntryRepository.existsByCompanyIdAndIdempotencyKey(companyId, "wf-leave-usage:" + leaveId))
                .thenReturn(false);
        when(leaveBalanceRepository.findByCompanyIdAndEmployeeIdAndLeaveTypeIdAndYear(companyId, employeeId, leaveTypeId, 2026))
                .thenReturn(Optional.of(balance));

        service.handleCallback(payload);

        assertThat(app.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(app.getApprovedBy()).isEqualTo(approverId);
        assertThat(balance.getUsedDays()).isEqualByComparingTo("3.00");
        assertThat(balance.getPendingDays()).isEqualByComparingTo("0.00");

        ArgumentCaptor<LeaveLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(LeaveLedgerEntry.class);
        verify(leaveLedgerEntryRepository).save(ledgerCaptor.capture());
        LeaveLedgerEntry savedLedger = ledgerCaptor.getValue();
        assertThat(savedLedger.getTxType()).isEqualTo(LeaveLedgerTxType.USAGE);
        assertThat(savedLedger.getDaysDelta()).isEqualByComparingTo("-2.00");
        assertThat(savedLedger.getBalanceAfter()).isEqualByComparingTo("9.00");
        assertThat(savedLedger.getIdempotencyKey()).isEqualTo("wf-leave-usage:" + leaveId);

        ArgumentCaptor<HrmsInboxEvent> inboxCaptor = ArgumentCaptor.forClass(HrmsInboxEvent.class);
        verify(inboxEventRepository).save(inboxCaptor.capture());
        assertThat(inboxCaptor.getValue().getProcessingStatus()).isEqualTo(OutboxStatus.PROCESSED);
        verify(hrNotificationService).enqueueLeaveDecision(app, "APPROVED");
    }

    @Test
    void duplicateCallback_isSafelyIgnoredViaInboxIdempotency() {
        UUID companyId = UUID.randomUUID();
        UUID leaveId = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();

        HrmsInboxEvent alreadyProcessed = HrmsInboxEvent.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .sourceService(HrWorkflowIntegrationService.SOURCE_WORKFLOW_SERVICE)
                .idempotencyKey(txnId + ":WORKFLOW_APPROVED:APPROVED")
                .processingStatus(OutboxStatus.PROCESSED)
                .build();

        when(inboxEventRepository.findByCompanyIdAndSourceServiceAndIdempotencyKey(
                companyId, HrWorkflowIntegrationService.SOURCE_WORKFLOW_SERVICE, txnId + ":WORKFLOW_APPROVED:APPROVED"))
                .thenReturn(Optional.of(alreadyProcessed));

        WorkflowCallbackPayload payload = WorkflowCallbackPayload.builder()
                .transactionId(txnId)
                .companyId(companyId)
                .documentType("LEAVE_APPLICATION")
                .documentId(leaveId)
                .eventType("WORKFLOW_APPROVED")
                .status("APPROVED")
                .build();

        service.handleCallback(payload);

        verifyNoInteractions(leaveApplicationRepository, leaveBalanceRepository, leaveLedgerEntryRepository);
        verify(inboxEventRepository, never()).save(any());
    }

    @Test
    void paidPayrollRun_ignoresWorkflowCallbackMutation() {
        UUID companyId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();

        PayrollRun paidRun = PayrollRun.builder()
                .payrollMonth(12)
                .payrollYear(2026)
                .status(PayrollRunStatus.PAID)
                .build();
        paidRun.setId(runId);
        paidRun.setCompanyId(companyId);

        when(inboxEventRepository.findByCompanyIdAndSourceServiceAndIdempotencyKey(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId))
                .thenReturn(Optional.of(paidRun));

        WorkflowCallbackPayload payload = WorkflowCallbackPayload.builder()
                .transactionId(txnId)
                .companyId(companyId)
                .documentType("PAYROLL_RUN")
                .documentId(runId)
                .eventType("WORKFLOW_REJECTED")
                .status("REJECTED")
                .build();

        service.handleCallback(payload);

        assertThat(paidRun.getStatus()).isEqualTo(PayrollRunStatus.PAID);
        verify(payrollRunRepository, never()).save(any());
    }
}
