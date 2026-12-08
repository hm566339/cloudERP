package com.mark2.hrms.report.controller;

import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.attendance.repository.AttendanceRecordRepository;
import com.mark2.hrms.common.enums.ApprovalStatus;
import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.leave.entity.LeaveBalance;
import com.mark2.hrms.leave.entity.LeaveType;
import com.mark2.hrms.leave.repository.LeaveApplicationRepository;
import com.mark2.hrms.leave.repository.LeaveBalanceRepository;
import com.mark2.hrms.leave.repository.LeaveTypeRepository;
import com.mark2.hrms.payroll.entity.PayrollItem;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.repository.PayrollItemRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import com.mark2.hrms.report.service.HrReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HrReportControllerTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private AttendanceRecordRepository attendanceRecordRepository;
    @Mock private LeaveApplicationRepository leaveApplicationRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private PayrollRunRepository payrollRunRepository;
    @Mock private PayrollItemRepository payrollItemRepository;

    private HrReportController controller;

    @BeforeEach
    void setUp() {
        HrReportService service = new HrReportService(
                employeeRepository, attendanceRecordRepository, leaveApplicationRepository,
                leaveBalanceRepository, leaveTypeRepository, payrollRunRepository, payrollItemRepository);
        controller = new HrReportController(service);
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void reportEndpoints_aggregateAttendanceLeavePayrollAndStatutorySummaries() {
        UUID companyId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID leaveTypeId = UUID.randomUUID();
        UUID runId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);

        Employee emp = Employee.builder().employeeCode("E-1").fullName("Kiran Rao").build();
        emp.setId(empId);
        when(employeeRepository.findAllByCompanyIdAndIsDeletedFalse(companyId)).thenReturn(List.of(emp));

        AttendanceRecord rec = AttendanceRecord.builder()
                .employeeId(empId).attendanceDate(LocalDate.of(2026, 12, 8))
                .status(AttendanceStatus.PRESENT).workingHours(new BigDecimal("8.50"))
                .overtimeHours(new BigDecimal("0.50")).build();
        when(attendanceRecordRepository.findAllByCompanyIdAndAttendanceDateBetweenAndIsDeletedFalse(
                eq(companyId), any(), any())).thenReturn(List.of(rec));

        var attResp = controller.attendanceSummary(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null, null).getBody().getData();
        assertThat(attResp.getPresentCount()).isEqualTo(1);
        assertThat(attResp.getTotalOvertimeHours()).isEqualByComparingTo("0.50");

        LeaveApplication la = LeaveApplication.builder()
                .employeeId(empId).leaveTypeId(leaveTypeId)
                .fromDate(LocalDate.of(2026, 12, 5)).toDate(LocalDate.of(2026, 12, 6))
                .totalDays(new BigDecimal("2.00")).status(ApprovalStatus.APPROVED).build();
        when(leaveApplicationRepository.findAllByCompanyIdAndIsDeletedFalse(companyId)).thenReturn(List.of(la));
        when(leaveTypeRepository.findByIdAndCompanyIdAndIsDeletedFalse(leaveTypeId, companyId))
                .thenReturn(Optional.of(LeaveType.builder().code("CL").isPaid(true).build()));
        when(leaveBalanceRepository.findAllByCompanyId(companyId)).thenReturn(List.of(
                LeaveBalance.builder().employeeId(empId).leaveTypeId(leaveTypeId).year(2026)
                        .allocatedDays(new BigDecimal("12.00")).usedDays(new BigDecimal("2.00")).build()));

        var leaveResp = controller.leaveRegister(2026, null, null).getBody().getData();
        assertThat(leaveResp.getApprovedCount()).isEqualTo(1);
        assertThat(leaveResp.getBalances()).hasSize(1);

        PayrollRun run = PayrollRun.builder().payrollMonth(12).payrollYear(2026).build();
        run.setId(runId);
        PayrollItem item = PayrollItem.builder()
                .payrollRunId(runId).employeeId(empId)
                .grossEarnings(new BigDecimal("30000.00"))
                .pfDeduction(new BigDecimal("1800.00"))
                .esiDeduction(BigDecimal.ZERO)
                .ptDeduction(new BigDecimal("200.00"))
                .tdsDeduction(new BigDecimal("1000.00"))
                .totalDeductions(new BigDecimal("3000.00"))
                .netPay(new BigDecimal("27000.00"))
                .build();
        when(payrollRunRepository.findAllByCompanyIdAndIsDeletedFalse(companyId)).thenReturn(List.of(run));
        when(payrollItemRepository.findAllByCompanyIdAndPayrollRunIdAndIsDeletedFalse(companyId, runId))
                .thenReturn(List.of(item));

        var payResp = controller.payrollRegister(12, 2026, null, null).getBody().getData();
        assertThat(payResp.getTotalGrossEarnings()).isEqualByComparingTo("30000.00");
        assertThat(payResp.getTotalNetPay()).isEqualByComparingTo("27000.00");

        var statResp = controller.pfSummary(12, 2026, null).getBody().getData();
        assertThat(statResp.getRuleType()).isEqualTo("PF");
        assertThat(statResp.getPfEmployeeTotal()).isEqualByComparingTo("1800.00");
        assertThat(statResp.getTdsTotal()).isEqualByComparingTo("1000.00");
    }
}
