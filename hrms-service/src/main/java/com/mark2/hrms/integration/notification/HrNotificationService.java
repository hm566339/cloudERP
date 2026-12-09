package com.mark2.hrms.integration.notification;

import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import com.mark2.hrms.integration.entity.NotificationDispatchLog;
import com.mark2.hrms.integration.outbox.HrmsOutboxPollerService;
import com.mark2.hrms.integration.repository.NotificationDispatchLogRepository;
import com.mark2.hrms.integration.workflow.WorkflowServiceClient;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.entity.Payslip;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrNotificationService {

    public static final String CHANNEL_HR_CHAT = "HR & Payroll";

    private final HrmsOutboxPollerService outboxPollerService;
    private final NotificationDispatchLogRepository dispatchLogRepository;
    private final EmployeeRepository employeeRepository;
    private final CommunicationServiceClient communicationClient;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;

    @Transactional
    public void enqueueLeaveSubmitted(LeaveApplication app) {
        UUID companyId = app.getCompanyId();
        log.info("Enqueuing leave submitted notifications: companyId={}, leaveApplicationId={}, employeeId={}",
                companyId, app.getId(), app.getEmployeeId());
        Employee emp = employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(app.getEmployeeId(), companyId).orElse(null);
        Employee manager = (emp != null && emp.getReportingManagerId() != null)
                ? employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(emp.getReportingManagerId(), companyId).orElse(null)
                : null;

        String empName = emp != null ? emp.getFullName() : "Employee";
        String managerName = manager != null ? manager.getFullName() : "Manager";
        String recipientEmail = (manager != null && StringUtils.hasText(manager.getWorkEmail()))
                ? manager.getWorkEmail()
                : (emp != null ? emp.getWorkEmail() : null);

        Map<String, Object> templateData = new LinkedHashMap<>();
        templateData.put("companyId", companyId.toString());
        templateData.put("employeeId", app.getEmployeeId().toString());
        templateData.put("employeeName", empName);
        templateData.put("managerName", managerName);
        templateData.put("recipientEmail", recipientEmail);
        templateData.put("leaveType", app.getLeaveTypeId().toString());
        templateData.put("startDate", app.getFromDate().toString());
        templateData.put("endDate", app.getToDate().toString());
        templateData.put("fromDate", app.getFromDate().toString());
        templateData.put("toDate", app.getToDate().toString());
        templateData.put("days", app.getTotalDays());
        templateData.put("totalDays", app.getTotalDays().toString());
        templateData.put("reason", app.getReason());

        if (StringUtils.hasText(recipientEmail)) {
            enqueueEmail(companyId, app.getEmployeeId(), "LEAVE_APPLICATION", app.getId(),
                    "HR_LEAVE_APPLIED", recipientEmail, "Leave Request Submitted by " + empName,
                    "hr-leave-applied-email:" + app.getId(), templateData);
        }

        List<UUID> notifyUsers = new ArrayList<>();
        if (manager != null && manager.getAuthUserId() != null) notifyUsers.add(manager.getAuthUserId());
        if (emp != null && emp.getAuthUserId() != null && !notifyUsers.contains(emp.getAuthUserId())) {
            notifyUsers.add(emp.getAuthUserId());
        }

        String chatContent = String.format("%s applied for leave (%s to %s, %s days). Reason: %s",
                empName, app.getFromDate(), app.getToDate(), app.getTotalDays(), app.getReason());
        enqueueChat(companyId, app.getEmployeeId(), "LEAVE_APPLICATION", app.getId(),
                "HR_LEAVE_SUBMITTED", chatContent, notifyUsers, "New Leave Request",
                "hr-leave-applied-chat:" + app.getId());

        enqueueDomainEvent(companyId, "LEAVE_APPLICATION", app.getId(),
                "LA-" + app.getId().toString().substring(0, 8),
                "HR_LEAVE_REQUESTED", "hr-leave-requested-event:" + app.getId(), templateData);
    }

    @Transactional
    public void enqueueLeaveDecision(LeaveApplication app, String decisionStatus) {
        UUID companyId = app.getCompanyId();
        log.info("Enqueuing leave decision notifications: companyId={}, leaveApplicationId={}, decisionStatus={}",
                companyId, app.getId(), decisionStatus);
        Employee emp = employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(app.getEmployeeId(), companyId).orElse(null);
        String empName = emp != null ? emp.getFullName() : "Employee";
        String recipientEmail = emp != null ? emp.getWorkEmail() : null;

        Map<String, Object> templateData = new LinkedHashMap<>();
        templateData.put("companyId", companyId.toString());
        templateData.put("employeeId", app.getEmployeeId().toString());
        templateData.put("employeeName", empName);
        templateData.put("recipientEmail", recipientEmail);
        templateData.put("status", decisionStatus);
        templateData.put("decisionStatus", decisionStatus);
        templateData.put("startDate", app.getFromDate().toString());
        templateData.put("endDate", app.getToDate().toString());
        templateData.put("fromDate", app.getFromDate().toString());
        templateData.put("toDate", app.getToDate().toString());
        templateData.put("days", app.getTotalDays());
        templateData.put("totalDays", app.getTotalDays().toString());
        templateData.put("remarks", app.getRejectionReason() != null ? app.getRejectionReason() : "Processed via workflow");

        if (StringUtils.hasText(recipientEmail)) {
            enqueueEmail(companyId, app.getEmployeeId(), "LEAVE_APPLICATION", app.getId(),
                    "HR_LEAVE_DECIDED", recipientEmail, "Leave Request " + decisionStatus,
                    "hr-leave-decided-email:" + app.getId() + ":" + decisionStatus, templateData);
        }

        List<UUID> notifyUsers = new ArrayList<>();
        if (emp != null && emp.getAuthUserId() != null) notifyUsers.add(emp.getAuthUserId());

        String chatContent = String.format("Leave request for %s (%s to %s) has been %s.",
                empName, app.getFromDate(), app.getToDate(), decisionStatus);
        enqueueChat(companyId, app.getEmployeeId(), "LEAVE_APPLICATION", app.getId(),
                "HR_LEAVE_" + decisionStatus, chatContent, notifyUsers, "Leave Request " + decisionStatus,
                "hr-leave-decided-chat:" + app.getId() + ":" + decisionStatus);

        enqueueDomainEvent(companyId, "LEAVE_APPLICATION", app.getId(),
                "LA-" + app.getId().toString().substring(0, 8),
                "HR_LEAVE_DECISION_RECORDED", "hr-leave-decision-event:" + app.getId() + ":" + decisionStatus, templateData);
    }

    @Transactional
    public void enqueueAttendanceAnomaly(AttendanceRecord record, String anomalyType) {
        UUID companyId = record.getCompanyId();
        Employee emp = employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(record.getEmployeeId(), companyId).orElse(null);
        Employee manager = (emp != null && emp.getReportingManagerId() != null)
                ? employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(emp.getReportingManagerId(), companyId).orElse(null)
                : null;
        String empName = emp != null ? emp.getFullName() : "Employee";
        String recipientEmail = (manager != null && StringUtils.hasText(manager.getWorkEmail()))
                ? manager.getWorkEmail()
                : (emp != null ? emp.getWorkEmail() : null);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", companyId.toString());
        payload.put("employeeId", record.getEmployeeId().toString());
        payload.put("employeeName", empName);
        payload.put("recipientEmail", recipientEmail != null ? recipientEmail : "HR_MANAGER");
        payload.put("date", record.getAttendanceDate().toString());
        payload.put("anomalyType", anomalyType);
        payload.put("lateMinutes", record.getLateMinutes());
        payload.put("earlyDepartureMinutes", record.getEarlyDepartureMinutes());
        payload.put("workingHours", record.getWorkingHours());

        String idemKey = "hr-attendance-anomaly:" + record.getId() + ":" + record.getAttendanceDate() + ":" + anomalyType;
        enqueueDomainEvent(companyId, "ATTENDANCE_RECORD", record.getId(),
                "ATT-" + record.getAttendanceDate(),
                "HR_ATTENDANCE_ANOMALY_DETECTED", idemKey, payload);
    }

    @Transactional
    public void enqueuePayrollCalculated(PayrollRun run, int employeeCount) {
        UUID companyId = run.getCompanyId();
        String period = String.format("%02d/%d", run.getPayrollMonth(), run.getPayrollYear());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", companyId.toString());
        payload.put("payrollRunId", run.getId().toString());
        payload.put("period", period);
        payload.put("totalNetPay", run.getTotalNet());
        payload.put("totalGross", run.getTotalGross());
        payload.put("employeeCount", employeeCount);
        payload.put("calculationVersion", run.getCalculationVersion());

        String idemKey = "hr-payroll-calculated:" + run.getId() + ":v" + (run.getCalculationVersion() != null ? run.getCalculationVersion() : 1);
        enqueueDomainEvent(companyId, "PAYROLL_RUN", run.getId(),
                "PR-" + period,
                "HR_PAYROLL_CALCULATED", idemKey, payload);
    }

    @Transactional
    public void enqueuePayrollFinalized(PayrollRun run, int employeeCount) {
        UUID companyId = run.getCompanyId();
        String period = String.format("%02d/%d", run.getPayrollMonth(), run.getPayrollYear());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", companyId.toString());
        payload.put("payrollRunId", run.getId().toString());
        payload.put("period", period);
        payload.put("totalNetPay", run.getTotalNet());
        payload.put("totalGross", run.getTotalGross());
        payload.put("employeeCount", employeeCount);
        payload.put("status", run.getStatus() != null ? run.getStatus().name() : "APPROVED");

        String idemKey = "hr-payroll-finalized:" + run.getId();
        enqueueDomainEvent(companyId, "PAYROLL_RUN", run.getId(),
                "PR-" + period,
                "HR_PAYROLL_FINALIZED", idemKey, payload);
    }

    @Transactional
    public void enqueuePayslipReady(Payslip payslip) {
        UUID companyId = payslip.getCompanyId();
        log.info("Enqueuing payslip ready notifications: companyId={}, payslipId={}, employeeId={}",
                companyId, payslip.getId(), payslip.getEmployeeId());
        Employee emp = employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(payslip.getEmployeeId(), companyId).orElse(null);
        String empName = emp != null ? emp.getFullName() : "Employee";
        String recipientEmail = emp != null ? emp.getWorkEmail() : null;
        String period = String.format("%02d/%d", payslip.getPayrollMonth(), payslip.getPayrollYear());

        Map<String, Object> templateData = new LinkedHashMap<>();
        templateData.put("employeeName", empName);
        templateData.put("payslipNumber", payslip.getPayslipNumber());
        templateData.put("period", period);

        if (StringUtils.hasText(recipientEmail)) {
            enqueueEmail(companyId, payslip.getEmployeeId(), "PAYSLIP", payslip.getId(),
                    "HR_PAYSLIP_READY", recipientEmail,
                    "Payslip " + payslip.getPayslipNumber() + " Ready (" + period + ")",
                    "hr-payslip-ready-email:" + payslip.getId(), templateData);
        }

        List<UUID> notifyUsers = new ArrayList<>();
        if (emp != null && emp.getAuthUserId() != null) notifyUsers.add(emp.getAuthUserId());

        String chatContent = String.format("Payslip %s for %s is ready for %s.",
                payslip.getPayslipNumber(), period, empName);
        enqueueChat(companyId, payslip.getEmployeeId(), "PAYSLIP", payslip.getId(),
                "HR_PAYSLIPS_READY", chatContent, notifyUsers, "Payslip Ready",
                "hr-payslip-ready-chat:" + payslip.getId());

        enqueueDomainEvent(companyId, "PAYSLIP", payslip.getId(),
                payslip.getPayslipNumber(),
                "HR_PAYSLIPS_READY", "hr-payslip-ready-event:" + payslip.getId(), templateData);
    }

    private void enqueueEmail(UUID companyId, UUID employeeId, String aggregateType, UUID aggregateId,
                              String templateCode, String recipient, String subject,
                              String idempotencyKey, Map<String, Object> templateData) {
        if (!dispatchLogRepository.existsByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)) {
            dispatchLogRepository.save(NotificationDispatchLog.builder()
                    .companyId(companyId)
                    .employeeId(employeeId)
                    .eventType(templateCode)
                    .channel("EMAIL")
                    .idempotencyKey(idempotencyKey)
                    .dispatchStatus(IntegrationSyncStatus.PENDING)
                    .build());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("templateCode", templateCode);
        payload.put("recipient", recipient);
        payload.put("subject", subject);
        payload.put("idempotencyKey", idempotencyKey);
        payload.put("templateData", templateData);

        outboxPollerService.enqueueEvent(companyId, aggregateType, aggregateId,
                HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_EMAIL, idempotencyKey, null,
                objectMapper.valueToTree(payload));
    }

    private void enqueueChat(UUID companyId, UUID employeeId, String aggregateType, UUID aggregateId,
                             String eventType, String content, List<UUID> notifyUsers,
                             String title, String idempotencyKey) {
        if (!dispatchLogRepository.existsByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)) {
            dispatchLogRepository.save(NotificationDispatchLog.builder()
                    .companyId(companyId)
                    .employeeId(employeeId)
                    .eventType(eventType)
                    .channel("CHAT")
                    .idempotencyKey(idempotencyKey)
                    .dispatchStatus(IntegrationSyncStatus.PENDING)
                    .build());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channelName", CHANNEL_HR_CHAT);
        payload.put("eventType", eventType);
        payload.put("referenceId", aggregateId.toString());
        payload.put("content", content);
        payload.put("notifyUserIds", notifyUsers);
        payload.put("notificationTitle", title);
        payload.put("idempotencyKey", idempotencyKey);

        outboxPollerService.enqueueEvent(companyId, aggregateType, aggregateId,
                HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_CHAT, idempotencyKey, null,
                objectMapper.valueToTree(payload));
    }

    private void enqueueDomainEvent(UUID companyId, String docType, UUID docId, String docNumber,
                                    String eventName, String idempotencyKey, Map<String, Object> data) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventName", eventName);
        payload.put("documentType", docType);
        payload.put("documentId", docId.toString());
        payload.put("documentNumber", docNumber);
        payload.put("payload", data);

        outboxPollerService.enqueueEvent(companyId, docType, docId,
                HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT, idempotencyKey, null,
                objectMapper.valueToTree(payload));
    }

    @Transactional
    public void dispatchOutboxEvent(HrmsOutboxEvent event) {
        JsonNode p = event.getPayload();
        String eventType = event.getEventType();
        log.debug("Dispatching HR notification outbox event: companyId={}, eventId={}, eventType={}",
                event.getCompanyId(), event.getId(), eventType);

        if (HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_EMAIL.equals(eventType)) {
            String idemKey = event.getIdempotencyKey();
            NotificationDispatchLog logEntry = dispatchLogRepository
                    .findByCompanyIdAndIdempotencyKey(event.getCompanyId(), idemKey).orElse(null);
            try {
                Map<String, Object> data = p.has("templateData")
                        ? objectMapper.convertValue(p.get("templateData"), new TypeReference<Map<String, Object>>() {})
                        : Map.of();
                CommunicationServiceClient.EmailDispatchResult res = communicationClient.sendEmail(
                        CommunicationServiceClient.SendEmailCommand.builder()
                                .companyId(event.getCompanyId())
                                .templateCode(p.get("templateCode").asText())
                                .recipient(p.get("recipient").asText())
                                .subject(p.get("subject").asText())
                                .templateData(data)
                                .idempotencyKey(idemKey)
                                .async(false)
                                .build());
                if (logEntry != null) {
                    logEntry.setDispatchStatus(IntegrationSyncStatus.SYNCED);
                    logEntry.setDispatchedAt(OffsetDateTime.now());
                    if (res != null) logEntry.setCommunicationRequestId(res.getNotificationRequestId());
                    dispatchLogRepository.save(logEntry);
                }
                log.info("Dispatched HR email notification: companyId={}, eventId={}, templateCode={}",
                        event.getCompanyId(), event.getId(), p.get("templateCode").asText());
            } catch (Exception ex) {
                log.warn("Failed to dispatch HR email notification: companyId={}, eventId={}, error={}",
                        event.getCompanyId(), event.getId(), ex.getMessage());
                markDispatchFailed(logEntry, ex.getMessage());
                throw ex;
            }
        } else if (HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_CHAT.equals(eventType)) {
            String idemKey = event.getIdempotencyKey();
            NotificationDispatchLog logEntry = dispatchLogRepository
                    .findByCompanyIdAndIdempotencyKey(event.getCompanyId(), idemKey).orElse(null);
            try {
                List<UUID> notifyIds = p.has("notifyUserIds")
                        ? objectMapper.convertValue(p.get("notifyUserIds"), new TypeReference<List<UUID>>() {})
                        : List.of();
                communicationClient.postChatEvent(CommunicationServiceClient.ChatEventCommand.builder()
                        .companyId(event.getCompanyId())
                        .channelName(p.get("channelName").asText())
                        .senderName("HRMS Service")
                        .eventType(p.get("eventType").asText())
                        .referenceId(UUID.fromString(p.get("referenceId").asText()))
                        .content(p.get("content").asText())
                        .notifyUserIds(notifyIds)
                        .notifyChannelMembers(true)
                        .sendBellNotification(true)
                        .notificationTitle(p.get("notificationTitle").asText())
                        .notificationMessage(p.get("content").asText())
                        .metadata(Map.of("source", "hrms-service"))
                        .build());
                if (logEntry != null) {
                    logEntry.setDispatchStatus(IntegrationSyncStatus.SYNCED);
                    logEntry.setDispatchedAt(OffsetDateTime.now());
                    dispatchLogRepository.save(logEntry);
                }
                log.info("Dispatched HR chat notification: companyId={}, eventId={}, channel={}",
                        event.getCompanyId(), event.getId(), p.get("channelName").asText());
            } catch (Exception ex) {
                log.warn("Failed to dispatch HR chat notification: companyId={}, eventId={}, error={}",
                        event.getCompanyId(), event.getId(), ex.getMessage());
                markDispatchFailed(logEntry, ex.getMessage());
                throw ex;
            }
        } else if (HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT.equals(eventType)) {
            Map<String, Object> data = p.has("payload")
                    ? objectMapper.convertValue(p.get("payload"), new TypeReference<Map<String, Object>>() {})
                    : Map.of();
            workflowServiceClient.publishDomainEvent(
                    event.getCompanyId(),
                    p.get("eventName").asText(),
                    p.get("documentType").asText(),
                    UUID.fromString(p.get("documentId").asText()),
                    p.get("documentNumber").asText(),
                    data
            );
        }
    }

    private void markDispatchFailed(NotificationDispatchLog logEntry, String error) {
        if (logEntry != null) {
            logEntry.setDispatchStatus(IntegrationSyncStatus.FAILED);
            logEntry.setRetryCount(logEntry.getRetryCount() + 1);
            logEntry.setLastErrorMessage(error);
            dispatchLogRepository.save(logEntry);
        }
    }
}
