package com.mark2.hrms.integration.notification;

import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.common.enums.IntegrationSyncStatus;
import com.mark2.hrms.common.enums.OutboxStatus;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import com.mark2.hrms.integration.entity.NotificationDispatchLog;
import com.mark2.hrms.integration.outbox.HrmsOutboxPollerService;
import com.mark2.hrms.integration.repository.NotificationDispatchLogRepository;
import com.mark2.hrms.integration.workflow.WorkflowServiceClient;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.payroll.entity.PayrollRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HrNotificationServiceTest {

    @Mock private HrmsOutboxPollerService outboxPollerService;
    @Mock private NotificationDispatchLogRepository dispatchLogRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private CommunicationServiceClient communicationClient;
    @Mock private WorkflowServiceClient workflowServiceClient;

    private ObjectMapper objectMapper;
    private HrNotificationService service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new HrNotificationService(
                outboxPollerService,
                dispatchLogRepository,
                employeeRepository,
                communicationClient,
                workflowServiceClient,
                objectMapper
        );
    }

    @Test
    void enqueueLeaveSubmitted_createsEmailChatAndDomainEventOutboxEntries() {
        UUID companyId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID mgrId = UUID.randomUUID();
        UUID leaveId = UUID.randomUUID();

        Employee emp = Employee.builder()
                .fullName("Asha Rao")
                .workEmail("asha@company.com")
                .reportingManagerId(mgrId)
                .authUserId(UUID.randomUUID())
                .build();
        emp.setId(empId);
        emp.setCompanyId(companyId);

        Employee mgr = Employee.builder()
                .fullName("Vikram Singh")
                .workEmail("vikram@company.com")
                .authUserId(UUID.randomUUID())
                .build();
        mgr.setId(mgrId);
        mgr.setCompanyId(companyId);

        LeaveApplication app = LeaveApplication.builder()
                .employeeId(empId)
                .leaveTypeId(UUID.randomUUID())
                .fromDate(LocalDate.of(2026, 12, 15))
                .toDate(LocalDate.of(2026, 12, 16))
                .totalDays(new BigDecimal("2.00"))
                .reason("Medical")
                .build();
        app.setId(leaveId);
        app.setCompanyId(companyId);

        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(empId, companyId)).thenReturn(Optional.of(emp));
        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(mgrId, companyId)).thenReturn(Optional.of(mgr));
        when(dispatchLogRepository.existsByCompanyIdAndIdempotencyKey(eq(companyId), anyString())).thenReturn(false);

        service.enqueueLeaveSubmitted(app);

        verify(dispatchLogRepository, times(2)).save(any(NotificationDispatchLog.class));

        ArgumentCaptor<String> eventTypeCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxPollerService, times(3)).enqueueEvent(
                eq(companyId), eq("LEAVE_APPLICATION"), eq(leaveId),
                eventTypeCaptor.capture(), anyString(), isNull(), any(JsonNode.class));

        assertThat(eventTypeCaptor.getAllValues()).containsExactlyInAnyOrder(
                HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_EMAIL,
                HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_CHAT,
                HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT
        );
    }

    @Test
    void dispatchOutboxEvent_sendsEmailChatAndDomainEventAndMarksSynced() {
        UUID companyId = UUID.randomUUID();
        UUID leaveId = UUID.randomUUID();
        UUID commReqId = UUID.randomUUID();

        // 1. Email dispatch
        String emailKey = "hr-leave-decided-email:" + leaveId + ":APPROVED";
        NotificationDispatchLog emailLog = NotificationDispatchLog.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .idempotencyKey(emailKey)
                .dispatchStatus(IntegrationSyncStatus.PENDING)
                .build();

        HrmsOutboxEvent emailEvent = HrmsOutboxEvent.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .aggregateId(leaveId)
                .eventType(HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_EMAIL)
                .idempotencyKey(emailKey)
                .status(OutboxStatus.PROCESSING)
                .payload(objectMapper.valueToTree(Map.of(
                        "templateCode", "HR_LEAVE_DECIDED",
                        "recipient", "asha@company.com",
                        "subject", "Leave Request APPROVED",
                        "templateData", Map.of("status", "APPROVED")
                )))
                .build();

        when(dispatchLogRepository.findByCompanyIdAndIdempotencyKey(companyId, emailKey)).thenReturn(Optional.of(emailLog));
        when(communicationClient.sendEmail(any()))
                .thenReturn(new CommunicationServiceClient.EmailDispatchResult(commReqId, "SENT", "OK"));

        service.dispatchOutboxEvent(emailEvent);
        assertThat(emailLog.getDispatchStatus()).isEqualTo(IntegrationSyncStatus.SYNCED);
        assertThat(emailLog.getCommunicationRequestId()).isEqualTo(commReqId);

        // 2. Chat dispatch
        String chatKey = "hr-leave-decided-chat:" + leaveId + ":APPROVED";
        NotificationDispatchLog chatLog = NotificationDispatchLog.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .idempotencyKey(chatKey)
                .dispatchStatus(IntegrationSyncStatus.PENDING)
                .build();
        HrmsOutboxEvent chatEvent = HrmsOutboxEvent.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .aggregateId(leaveId)
                .eventType(HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_CHAT)
                .idempotencyKey(chatKey)
                .status(OutboxStatus.PROCESSING)
                .payload(objectMapper.valueToTree(Map.of(
                        "channelName", HrNotificationService.CHANNEL_HR_CHAT,
                        "eventType", "HR_LEAVE_APPROVED",
                        "referenceId", leaveId.toString(),
                        "content", "Approved",
                        "notifyUserIds", List.of(),
                        "notificationTitle", "Leave Approved"
                )))
                .build();
        when(dispatchLogRepository.findByCompanyIdAndIdempotencyKey(companyId, chatKey)).thenReturn(Optional.of(chatLog));

        service.dispatchOutboxEvent(chatEvent);
        verify(communicationClient).postChatEvent(any());
        assertThat(chatLog.getDispatchStatus()).isEqualTo(IntegrationSyncStatus.SYNCED);

        // 3. Domain event publish
        HrmsOutboxEvent domainEvent = HrmsOutboxEvent.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .aggregateId(leaveId)
                .eventType(HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT)
                .idempotencyKey("hr-leave-decided-event:" + leaveId + ":APPROVED")
                .status(OutboxStatus.PROCESSING)
                .payload(objectMapper.valueToTree(Map.of(
                        "eventName", "HR_LEAVE_APPROVED",
                        "documentType", "LEAVE_APPLICATION",
                        "documentId", leaveId.toString(),
                        "documentNumber", "LA-1234",
                        "payload", Map.of("status", "APPROVED")
                )))
                .build();

        service.dispatchOutboxEvent(domainEvent);
        verify(workflowServiceClient).publishDomainEvent(
                eq(companyId), eq("HR_LEAVE_APPROVED"), eq("LEAVE_APPLICATION"),
                eq(leaveId), eq("LA-1234"), any());
    }

    @Test
    void enqueueHrAutomationEvents_emitsAttendanceAnomalyAndPayrollCalculatedAndFinalized() {
        UUID companyId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID attId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();

        Employee emp = Employee.builder().fullName("Neha Verma").workEmail("neha@company.com").build();
        emp.setId(empId);
        emp.setCompanyId(companyId);
        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(empId, companyId)).thenReturn(Optional.of(emp));

        AttendanceRecord att = AttendanceRecord.builder()
                .employeeId(empId)
                .attendanceDate(LocalDate.of(2026, 12, 9))
                .lateMinutes(25)
                .earlyDepartureMinutes(0)
                .workingHours(new BigDecimal("7.50"))
                .build();
        att.setId(attId);
        att.setCompanyId(companyId);

        PayrollRun run = PayrollRun.builder()
                .payrollMonth(12)
                .payrollYear(2026)
                .totalGross(new BigDecimal("250000.00"))
                .totalNet(new BigDecimal("215000.00"))
                .calculationVersion(1)
                .build();
        run.setId(runId);
        run.setCompanyId(companyId);

        service.enqueueAttendanceAnomaly(att, "LATE_ARRIVAL");
        service.enqueuePayrollCalculated(run, 12);
        service.enqueuePayrollFinalized(run, 12);

        ArgumentCaptor<JsonNode> payloadCaptor = ArgumentCaptor.forClass(JsonNode.class);
        verify(outboxPollerService, times(3)).enqueueEvent(
                eq(companyId), anyString(), any(UUID.class),
                eq(HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT),
                anyString(), isNull(), payloadCaptor.capture());

        List<String> eventNames = payloadCaptor.getAllValues().stream()
                .map(n -> n.get("eventName").asText())
                .toList();
        assertThat(eventNames).containsExactly(
                "HR_ATTENDANCE_ANOMALY_DETECTED",
                "HR_PAYROLL_CALCULATED",
                "HR_PAYROLL_FINALIZED"
        );
    }
}
