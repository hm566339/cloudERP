package com.mark2.hrms.integration.workflow;

import com.mark2.hrms.attendance.entity.AttendanceCorrection;
import com.mark2.hrms.attendance.repository.AttendanceCorrectionRepository;
import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.common.enums.LeaveLedgerTxType;
import com.mark2.hrms.common.enums.OutboxStatus;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.config.security.CurrentUserContext;
import com.mark2.hrms.ess.entity.HrRequest;
import com.mark2.hrms.ess.repository.HrRequestRepository;
import com.mark2.hrms.integration.entity.HrmsInboxEvent;
import com.mark2.hrms.integration.notification.HrNotificationService;
import com.mark2.hrms.integration.repository.HrmsInboxEventRepository;
import com.mark2.hrms.integration.workflow.dto.WorkflowCallbackPayload;
import com.mark2.hrms.integration.workflow.dto.WorkflowSubmitRequest;
import com.mark2.hrms.integration.workflow.dto.WorkflowTransactionResult;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.leave.entity.LeaveBalance;
import com.mark2.hrms.leave.entity.LeaveLedgerEntry;
import com.mark2.hrms.leave.repository.LeaveApplicationRepository;
import com.mark2.hrms.leave.repository.LeaveBalanceRepository;
import com.mark2.hrms.leave.repository.LeaveLedgerEntryRepository;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.entity.SalaryAdvance;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import com.mark2.hrms.payroll.repository.SalaryAdvanceRepository;
import com.mark2.hrms.payroll.service.PayrollCalculationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrWorkflowIntegrationService {

    public static final String SOURCE_WORKFLOW_SERVICE = "workflow-service";

    private final WorkflowServiceClient workflowServiceClient;
    private final HrmsInboxEventRepository inboxEventRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveLedgerEntryRepository leaveLedgerEntryRepository;
    private final AttendanceCorrectionRepository attendanceCorrectionRepository;
    private final SalaryAdvanceRepository salaryAdvanceRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final HrRequestRepository hrRequestRepository;
    private final HrNotificationService hrNotificationService;
    private final PayrollCalculationService payrollCalculationService;
    private final ObjectMapper objectMapper;

    @Value("${hrms.service.callback-base-url:http://hrms-service:8087}")
    private String callbackBaseUrl;

    @Transactional
    public WorkflowTransactionResult submitLeaveApplication(UUID id, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LeaveApplication entity = leaveApplicationRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + id));
        if (entity.getStatus() != ApprovalStatus.PENDING) {
            throw new BusinessRuleException("Leave application is not in PENDING state");
        }
        WorkflowTransactionResult result = submit("LEAVE_APPLICATION", id, "LA-" + id.toString().substring(0, 8), null, comments);
        entity.setWorkflowTransactionId(result.getId());
        entity.setWorkflowStatus(result.getStatus());
        entity.setWorkflowLastSyncedAt(OffsetDateTime.now());
        leaveApplicationRepository.save(entity);
        hrNotificationService.enqueueLeaveSubmitted(entity);
        return result;
    }

    @Transactional
    public WorkflowTransactionResult submitAttendanceCorrection(UUID id, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        AttendanceCorrection entity = attendanceCorrectionRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance correction not found: " + id));
        if (entity.getStatus() != ApprovalStatus.PENDING) {
            throw new BusinessRuleException("Attendance correction is not in PENDING state");
        }
        WorkflowTransactionResult result = submit("ATTENDANCE_CORRECTION", id, "AC-" + id.toString().substring(0, 8), null, comments);
        entity.setWorkflowTransactionId(result.getId());
        entity.setWorkflowStatus(result.getStatus());
        attendanceCorrectionRepository.save(entity);
        return result;
    }

    @Transactional
    public WorkflowTransactionResult submitSalaryAdvance(UUID id, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        SalaryAdvance entity = salaryAdvanceRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary advance not found: " + id));
        if (entity.getStatus() != ApprovalStatus.PENDING) {
            throw new BusinessRuleException("Salary advance is not in PENDING state");
        }
        WorkflowTransactionResult result = submit("SALARY_ADVANCE", id, "SA-" + id.toString().substring(0, 8), entity.getAmount(), comments);
        entity.setWorkflowTransactionId(result.getId());
        entity.setWorkflowStatus(result.getStatus());
        salaryAdvanceRepository.save(entity);
        return result;
    }

    @Transactional
    public WorkflowTransactionResult submitPayrollRun(UUID id, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollRun entity = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        if (entity.getStatus() == PayrollRunStatus.APPROVED || entity.getStatus() == PayrollRunStatus.PAID) {
            throw new BusinessRuleException("Payroll run is already finalized: " + entity.getStatus());
        }
        String docNum = String.format("PR-%d-%02d-%d", entity.getPayrollYear(), entity.getPayrollMonth(), entity.getRunNumber());
        WorkflowTransactionResult result = submit("PAYROLL_RUN", id, docNum, entity.getTotalNet(), comments);
        entity.setWorkflowTransactionId(result.getId());
        entity.setWorkflowStatus(result.getStatus());
        entity.setWorkflowLastSyncedAt(OffsetDateTime.now());
        entity.setStatus(PayrollRunStatus.PENDING_APPROVAL);
        payrollRunRepository.save(entity);
        return result;
    }

    @Transactional
    public WorkflowTransactionResult submitHrRequest(UUID id, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        HrRequest entity = hrRequestRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found: " + id));
        if (entity.getStatus() != ApprovalStatus.PENDING) {
            throw new BusinessRuleException("HR request is not in PENDING state");
        }
        WorkflowTransactionResult result = submit("HR_REQUEST", id, "HRR-" + id.toString().substring(0, 8), null, comments);
        entity.setWorkflowTransactionId(result.getId());
        entity.setWorkflowStatus(result.getStatus());
        hrRequestRepository.save(entity);
        return result;
    }

    private WorkflowTransactionResult submit(String documentType, UUID entityId, String docNumber,
                                             BigDecimal amount, String comments) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        UUID initiatedBy = CurrentUserContext.getUserId() != null
                ? CurrentUserContext.getUserId()
                : UUID.fromString("00000000-0000-0000-0000-000000000000");

        WorkflowSubmitRequest req = WorkflowSubmitRequest.builder()
                .companyId(companyId)
                .moduleName("HR")
                .entityType(documentType)
                .entityId(entityId)
                .documentType(documentType)
                .documentId(entityId)
                .documentNumber(docNumber)
                .callbackUrl(callbackBaseUrl + "/api/hr/workflow/callback")
                .initiatedBy(initiatedBy)
                .initiatedByName(CurrentUserContext.getUsername())
                .comments(comments)
                .amount(amount)
                .metadata(Map.of("sourceService", "hrms-service"))
                .build();
        return workflowServiceClient.submitTransaction(req);
    }

    @Transactional
    public void handleCallback(WorkflowCallbackPayload event) {
        UUID companyId = event.getCompanyId();
        UUID targetId = event.getEntityId() != null ? event.getEntityId() : event.getDocumentId();
        String docType = (event.getDocumentType() != null ? event.getDocumentType() : event.getEntityType());
        if (companyId == null || targetId == null || docType == null) {
            throw new BusinessRuleException("Missing companyId, documentType, or documentId in workflow callback");
        }

        String idempotencyKey = (event.getTransactionId() != null ? event.getTransactionId() : targetId)
                + ":" + (event.getEventType() != null ? event.getEventType() : "EVENT")
                + ":" + (event.getStatus() != null ? event.getStatus() : "");

        Optional<HrmsInboxEvent> existing = inboxEventRepository.findByCompanyIdAndSourceServiceAndIdempotencyKey(
                companyId, SOURCE_WORKFLOW_SERVICE, idempotencyKey);
        if (existing.isPresent() && existing.get().getProcessingStatus() == OutboxStatus.PROCESSED) {
            log.info("Ignoring duplicate workflow callback idempotencyKey={}", idempotencyKey);
            return;
        }

        JsonNode payloadNode = objectMapper.valueToTree(event);
        HrmsInboxEvent inbox = existing.orElseGet(() -> HrmsInboxEvent.builder()
                .companyId(companyId)
                .sourceService(SOURCE_WORKFLOW_SERVICE)
                .eventType(event.getEventType() != null ? event.getEventType() : "WORKFLOW_EVENT")
                .idempotencyKey(idempotencyKey)
                .payload(payloadNode)
                .processingStatus(OutboxStatus.PENDING)
                .build());

        try {
            applyWorkflowDecision(companyId, docType.trim().toUpperCase(Locale.ROOT), targetId, event);
            inbox.setProcessingStatus(OutboxStatus.PROCESSED);
            inbox.setProcessedAt(OffsetDateTime.now());
            inboxEventRepository.save(inbox);
        } catch (Exception ex) {
            inbox.setProcessingStatus(OutboxStatus.FAILED);
            inbox.setRetryCount(inbox.getRetryCount() + 1);
            inbox.setErrorMessage(ex.getMessage());
            inboxEventRepository.save(inbox);
            throw ex;
        }
    }

    private void applyWorkflowDecision(UUID companyId, String docType, UUID entityId, WorkflowCallbackPayload event) {
        String eventType = event.getEventType() != null ? event.getEventType().toUpperCase(Locale.ROOT) : "";
        OffsetDateTime now = OffsetDateTime.now();

        switch (docType) {
            case "LEAVE_APPLICATION" -> applyLeaveDecision(companyId, entityId, eventType, event, now);
            case "ATTENDANCE_CORRECTION" -> applyAttendanceCorrectionDecision(companyId, entityId, eventType, event);
            case "SALARY_ADVANCE" -> applySalaryAdvanceDecision(companyId, entityId, eventType, event);
            case "PAYROLL_RUN" -> applyPayrollRunDecision(companyId, entityId, eventType, event, now);
            case "HR_REQUEST" -> applyHrRequestDecision(companyId, entityId, eventType, event, now);
            default -> log.warn("Unhandled HR workflow documentType: {}", docType);
        }
    }

    private void applyLeaveDecision(UUID companyId, UUID id, String eventType,
                                    WorkflowCallbackPayload event, OffsetDateTime now) {
        LeaveApplication app = leaveApplicationRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + id));
        app.setWorkflowStatus(event.getStatus());
        app.setWorkflowLastSyncedAt(now);

        if ("WORKFLOW_APPROVED".equals(eventType)) {
            app.setStatus(ApprovalStatus.APPROVED);
            app.setApprovedBy(event.getActionByUserId());
            app.setApprovedAt(now);
            leaveApplicationRepository.save(app);
            recordLeaveApprovalLedger(app);
            hrNotificationService.enqueueLeaveDecision(app, "APPROVED");
        } else if ("WORKFLOW_REJECTED".equals(eventType)) {
            app.setStatus(ApprovalStatus.REJECTED);
            app.setRejectionReason(event.getComments());
            leaveApplicationRepository.save(app);
            hrNotificationService.enqueueLeaveDecision(app, "REJECTED");
        } else if ("WORKFLOW_CANCELLED".equals(eventType)) {
            app.setStatus(ApprovalStatus.CANCELLED);
            leaveApplicationRepository.save(app);
        } else {
            leaveApplicationRepository.save(app);
        }
    }

    private void recordLeaveApprovalLedger(LeaveApplication app) {
        String ledgerIdemKey = "wf-leave-usage:" + app.getId();
        if (leaveLedgerEntryRepository.existsByCompanyIdAndIdempotencyKey(app.getCompanyId(), ledgerIdemKey)) {
            return;
        }
        int year = app.getFromDate().getYear();
        Optional<LeaveBalance> balOpt = leaveBalanceRepository.findByCompanyIdAndEmployeeIdAndLeaveTypeIdAndYear(
                app.getCompanyId(), app.getEmployeeId(), app.getLeaveTypeId(), year);
        if (balOpt.isEmpty()) {
            return;
        }
        LeaveBalance bal = balOpt.get();
        bal.setUsedDays(bal.getUsedDays().add(app.getTotalDays()));
        BigDecimal newPending = bal.getPendingDays().subtract(app.getTotalDays());
        bal.setPendingDays(newPending.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : newPending);
        leaveBalanceRepository.save(bal);

        BigDecimal availableAfter = bal.getAllocatedDays()
                .add(bal.getAccruedDays())
                .add(bal.getCarriedForwardDays())
                .subtract(bal.getUsedDays());

        LeaveLedgerEntry entry = LeaveLedgerEntry.builder()
                .companyId(app.getCompanyId())
                .leaveBalanceId(bal.getId())
                .leaveApplicationId(app.getId())
                .txType(LeaveLedgerTxType.USAGE)
                .txDate(LocalDate.now())
                .daysDelta(app.getTotalDays().negate())
                .balanceAfter(availableAfter)
                .reason("Leave approved via workflow")
                .idempotencyKey(ledgerIdemKey)
                .createdBy(app.getApprovedBy())
                .build();
        leaveLedgerEntryRepository.save(entry);
    }

    private void applyAttendanceCorrectionDecision(UUID companyId, UUID id, String eventType, WorkflowCallbackPayload event) {
        AttendanceCorrection corr = attendanceCorrectionRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance correction not found: " + id));
        corr.setWorkflowStatus(event.getStatus());
        if ("WORKFLOW_APPROVED".equals(eventType)) {
            corr.setStatus(ApprovalStatus.APPROVED);
            corr.setApprovedBy(event.getActionByUserId());
            corr.setApprovedAt(OffsetDateTime.now());
        } else if ("WORKFLOW_REJECTED".equals(eventType)) {
            corr.setStatus(ApprovalStatus.REJECTED);
            corr.setRejectionReason(event.getComments());
        } else if ("WORKFLOW_CANCELLED".equals(eventType)) {
            corr.setStatus(ApprovalStatus.CANCELLED);
        }
        attendanceCorrectionRepository.save(corr);
    }

    private void applySalaryAdvanceDecision(UUID companyId, UUID id, String eventType, WorkflowCallbackPayload event) {
        SalaryAdvance adv = salaryAdvanceRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary advance not found: " + id));
        adv.setWorkflowStatus(event.getStatus());
        if ("WORKFLOW_APPROVED".equals(eventType)) {
            adv.setStatus(ApprovalStatus.APPROVED);
            adv.setApprovedBy(event.getActionByUserId());
        } else if ("WORKFLOW_REJECTED".equals(eventType)) {
            adv.setStatus(ApprovalStatus.REJECTED);
        } else if ("WORKFLOW_CANCELLED".equals(eventType)) {
            adv.setStatus(ApprovalStatus.CANCELLED);
        }
        salaryAdvanceRepository.save(adv);
    }

    private void applyPayrollRunDecision(UUID companyId, UUID id, String eventType,
                                         WorkflowCallbackPayload event, OffsetDateTime now) {
        PayrollRun run = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        if (run.getStatus() == PayrollRunStatus.PAID) {
            log.warn("Ignoring workflow callback for already PAID payroll run {}", id);
            return;
        }
        run.setWorkflowStatus(event.getStatus());
        run.setWorkflowLastSyncedAt(now);
        if ("WORKFLOW_APPROVED".equals(eventType)) {
            if (run.getStatus() != PayrollRunStatus.APPROVED) {
                run.setStatus(PayrollRunStatus.APPROVED);
                run.setApprovedBy(event.getActionByUserId());
                run.setApprovedAt(now);
            }
            payrollCalculationService.finalizeItemsForApprovedRun(companyId, run.getId(), now);
        } else if ("WORKFLOW_REJECTED".equals(eventType)) {
            if (run.getStatus() != PayrollRunStatus.APPROVED) {
                run.setStatus(PayrollRunStatus.DRAFT);
            }
        } else if ("WORKFLOW_CANCELLED".equals(eventType)) {
            if (run.getStatus() != PayrollRunStatus.APPROVED) {
                run.setStatus(PayrollRunStatus.CANCELLED);
            }
        }
        payrollRunRepository.save(run);
    }

    private void applyHrRequestDecision(UUID companyId, UUID id, String eventType,
                                        WorkflowCallbackPayload event, OffsetDateTime now) {
        HrRequest req = hrRequestRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found: " + id));
        req.setWorkflowStatus(event.getStatus());
        if ("WORKFLOW_APPROVED".equals(eventType)) {
            req.setStatus(ApprovalStatus.APPROVED);
            req.setResolvedBy(event.getActionByUserId());
            req.setResolvedAt(now);
            req.setResolutionNotes(event.getComments());
        } else if ("WORKFLOW_REJECTED".equals(eventType)) {
            req.setStatus(ApprovalStatus.REJECTED);
            req.setResolvedBy(event.getActionByUserId());
            req.setResolvedAt(now);
            req.setResolutionNotes(event.getComments());
        } else if ("WORKFLOW_CANCELLED".equals(eventType)) {
            req.setStatus(ApprovalStatus.CANCELLED);
        }
        hrRequestRepository.save(req);
    }
}
