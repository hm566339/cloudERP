package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.enums.SalaryComponentType;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.integration.notification.CommunicationServiceClient;
import com.mark2.hrms.integration.notification.HrNotificationService;
import com.mark2.hrms.integration.outbox.HrmsOutboxPollerService;
import com.mark2.hrms.integration.repository.NotificationDispatchLogRepository;
import com.mark2.hrms.integration.workflow.WorkflowServiceClient;
import com.mark2.hrms.payroll.controller.PayslipController;
import com.mark2.hrms.payroll.dto.response.PayslipResponse;
import com.mark2.hrms.payroll.entity.PayrollItem;
import com.mark2.hrms.payroll.entity.PayrollItemComponent;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.entity.Payslip;
import com.mark2.hrms.payroll.mapper.PayslipMapper;
import com.mark2.hrms.payroll.repository.PayrollItemComponentRepository;
import com.mark2.hrms.payroll.repository.PayrollItemRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import com.mark2.hrms.payroll.repository.PayslipRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayslipPdfAndEmailTest {

    @Mock private PayslipRepository payslipRepository;
    @Mock private PayrollItemRepository payrollItemRepository;
    @Mock private PayrollRunRepository payrollRunRepository;
    @Mock private PayrollItemComponentRepository componentRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private PayslipService payslipService;
    @Mock private PayslipMapper payslipMapper;
    @Mock private HrmsOutboxPollerService outboxPollerService;
    @Mock private NotificationDispatchLogRepository dispatchLogRepository;
    @Mock private CommunicationServiceClient communicationClient;
    @Mock private WorkflowServiceClient workflowServiceClient;

    private PayslipPdfService pdfService;
    private HrNotificationService notificationService;
    private PayslipController controller;

    @BeforeEach
    void setUp() {
        pdfService = new PayslipPdfService(
                payslipRepository, payrollItemRepository, payrollRunRepository, componentRepository, employeeRepository);
        notificationService = new HrNotificationService(
                outboxPollerService, dispatchLogRepository, employeeRepository,
                communicationClient, workflowServiceClient, new ObjectMapper());
        controller = new PayslipController(payslipService, pdfService, payslipRepository, payslipMapper, notificationService);
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void downloadPdf_generatesValidPdfBytes_andSendEmail_enqueuesHrPayslipsReadyNotification() {
        UUID companyId = UUID.randomUUID();
        UUID payslipId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);

        Payslip payslip = Payslip.builder()
                .companyId(companyId)
                .payrollItemId(itemId)
                .employeeId(empId)
                .payslipNumber("PS-2026-12-001")
                .payrollMonth(12)
                .payrollYear(2026)
                .build();
        payslip.setId(payslipId);

        PayrollItem item = PayrollItem.builder()
                .payrollRunId(runId)
                .employeeId(empId)
                .workingDays(new BigDecimal("26.00"))
                .presentDays(new BigDecimal("25.00"))
                .grossEarnings(new BigDecimal("50000.00"))
                .pfDeduction(new BigDecimal("1800.00"))
                .ptDeduction(new BigDecimal("200.00"))
                .totalDeductions(new BigDecimal("2000.00"))
                .netPay(new BigDecimal("48000.00"))
                .build();
        item.setId(itemId);

        PayrollRun run = PayrollRun.builder().status(PayrollRunStatus.APPROVED).build();
        run.setId(runId);

        Employee emp = Employee.builder()
                .employeeCode("EMP-101")
                .fullName("Priya Sharma")
                .workEmail("priya@mark2.in")
                .authUserId(UUID.randomUUID())
                .build();
        emp.setId(empId);

        PayrollItemComponent comp = PayrollItemComponent.builder()
                .componentCode("BASIC")
                .componentName("Basic Salary")
                .componentType(SalaryComponentType.EARNING)
                .amount(new BigDecimal("30000.00"))
                .build();

        when(payslipRepository.findByIdAndCompanyId(payslipId, companyId)).thenReturn(Optional.of(payslip));
        when(payrollItemRepository.findByIdAndCompanyIdAndIsDeletedFalse(itemId, companyId)).thenReturn(Optional.of(item));
        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId)).thenReturn(Optional.of(run));
        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(empId, companyId)).thenReturn(Optional.of(emp));
        when(componentRepository.findAllByCompanyIdAndPayrollItemId(companyId, itemId)).thenReturn(List.of(comp));

        ResponseEntity<byte[]> pdfResp = controller.downloadPdf(payslipId, false);
        assertThat(pdfResp.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(pdfResp.getBody()).isNotNull();
        assertThat(new String(pdfResp.getBody(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        when(payslipRepository.save(any(Payslip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(payslipMapper.toResponse(any(Payslip.class))).thenAnswer(inv -> {
            Payslip p = inv.getArgument(0);
            PayslipResponse r = new PayslipResponse();
            r.setId(p.getId());
            r.setEmailedAt(p.getEmailedAt());
            return r;
        });

        var emailResp = controller.sendEmail(payslipId);
        assertThat(emailResp.getBody().getData().getEmailedAt()).isNotNull();
        verify(outboxPollerService).enqueueEvent(eq(companyId), eq("PAYSLIP"), eq(payslipId),
                eq(HrmsOutboxPollerService.EVENT_HR_NOTIFICATION_EMAIL), contains("hr-payslip-ready-email"), isNull(), any());
        verify(outboxPollerService).enqueueEvent(eq(companyId), eq("PAYSLIP"), eq(payslipId),
                eq(HrmsOutboxPollerService.EVENT_HR_AUTOMATION_DOMAIN_EVENT), contains("hr-payslip-ready-event"), isNull(), any());
    }
}
