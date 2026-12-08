package com.mark2.hrms.report.service;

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
import com.mark2.hrms.report.dto.HrReportDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrReportService {

    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayrollItemRepository payrollItemRepository;

    @Transactional(readOnly = true)
    public AttendanceSummaryReport getAttendanceSummary(LocalDate fromDate, LocalDate toDate,
                                                        UUID employeeId, UUID departmentId) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LocalDate start = fromDate != null ? fromDate : LocalDate.now().withDayOfMonth(1);
        LocalDate end = toDate != null ? toDate : LocalDate.now();
        log.debug("Generating attendance summary report: companyId={}, from={}, to={}", companyId, start, end);

        Map<UUID, Employee> empMap = loadEmployeeMap(companyId);
        List<AttendanceRecord> records = attendanceRecordRepository
                .findAllByCompanyIdAndAttendanceDateBetweenAndIsDeletedFalse(companyId, start, end)
                .stream()
                .filter(r -> employeeId == null || employeeId.equals(r.getEmployeeId()))
                .filter(r -> {
                    if (departmentId == null) return true;
                    Employee e = empMap.get(r.getEmployeeId());
                    return e != null && departmentId.equals(e.getDepartmentId());
                })
                .toList();

        Map<UUID, List<AttendanceRecord>> byEmp = records.stream()
                .collect(Collectors.groupingBy(AttendanceRecord::getEmployeeId));

        List<AttendanceEmployeeSummary> rows = new ArrayList<>();
        for (Map.Entry<UUID, List<AttendanceRecord>> entry : byEmp.entrySet()) {
            Employee e = empMap.get(entry.getKey());
            List<AttendanceRecord> list = entry.getValue();
            rows.add(AttendanceEmployeeSummary.builder()
                    .employeeId(entry.getKey())
                    .employeeCode(e != null ? e.getEmployeeCode() : null)
                    .employeeName(e != null ? e.getFullName() : null)
                    .presentDays(list.stream().filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.WORK_FROM_HOME).count())
                    .absentDays(list.stream().filter(r -> r.getStatus() == AttendanceStatus.ABSENT).count())
                    .halfDays(list.stream().filter(r -> r.getStatus() == AttendanceStatus.HALF_DAY).count())
                    .lateDays(list.stream().filter(r -> r.getStatus() == AttendanceStatus.LATE).count())
                    .workingHours(list.stream().map(AttendanceRecord::getWorkingHours).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .overtimeHours(list.stream().map(AttendanceRecord::getOvertimeHours).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .build());
        }

        return AttendanceSummaryReport.builder()
                .fromDate(start)
                .toDate(end)
                .totalRecords(records.size())
                .presentCount(records.stream().filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.WORK_FROM_HOME).count())
                .absentCount(records.stream().filter(r -> r.getStatus() == AttendanceStatus.ABSENT).count())
                .halfDayCount(records.stream().filter(r -> r.getStatus() == AttendanceStatus.HALF_DAY).count())
                .lateCount(records.stream().filter(r -> r.getStatus() == AttendanceStatus.LATE).count())
                .leaveCount(records.stream().filter(r -> r.getStatus() == AttendanceStatus.LEAVE).count())
                .totalWorkingHours(records.stream().map(AttendanceRecord::getWorkingHours).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add))
                .totalOvertimeHours(records.stream().map(AttendanceRecord::getOvertimeHours).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add))
                .employees(rows)
                .build();
    }

    @Transactional(readOnly = true)
    public LeaveRegisterReport getLeaveRegister(Integer year, UUID employeeId, UUID leaveTypeId) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        int targetYear = year != null ? year : LocalDate.now().getYear();
        log.debug("Generating leave register report: companyId={}, year={}", companyId, targetYear);

        Map<UUID, Employee> empMap = loadEmployeeMap(companyId);
        Map<UUID, LeaveType> typeMap = new HashMap<>();

        List<LeaveApplication> apps = leaveApplicationRepository.findAllByCompanyIdAndIsDeletedFalse(companyId)
                .stream()
                .filter(a -> a.getFromDate() != null && a.getFromDate().getYear() == targetYear)
                .filter(a -> employeeId == null || employeeId.equals(a.getEmployeeId()))
                .filter(a -> leaveTypeId == null || leaveTypeId.equals(a.getLeaveTypeId()))
                .toList();

        BigDecimal totalApprovedDays = BigDecimal.ZERO;
        BigDecimal totalLwpDays = BigDecimal.ZERO;
        for (LeaveApplication a : apps) {
            if (a.getStatus() == ApprovalStatus.APPROVED && a.getTotalDays() != null) {
                totalApprovedDays = totalApprovedDays.add(a.getTotalDays());
                LeaveType lt = resolveLeaveType(companyId, a.getLeaveTypeId(), typeMap);
                if (lt != null && !Boolean.TRUE.equals(lt.getIsPaid())) {
                    totalLwpDays = totalLwpDays.add(a.getTotalDays());
                }
            }
        }

        List<LeaveBalance> balances = leaveBalanceRepository.findAllByCompanyId(companyId).stream()
                .filter(b -> Integer.valueOf(targetYear).equals(b.getYear()))
                .filter(b -> employeeId == null || employeeId.equals(b.getEmployeeId()))
                .filter(b -> leaveTypeId == null || leaveTypeId.equals(b.getLeaveTypeId()))
                .toList();

        List<LeaveBalanceRow> rows = balances.stream().map(b -> {
            Employee e = empMap.get(b.getEmployeeId());
            LeaveType lt = resolveLeaveType(companyId, b.getLeaveTypeId(), typeMap);
            return LeaveBalanceRow.builder()
                    .employeeId(b.getEmployeeId())
                    .employeeCode(e != null ? e.getEmployeeCode() : null)
                    .employeeName(e != null ? e.getFullName() : null)
                    .leaveTypeId(b.getLeaveTypeId())
                    .leaveTypeCode(lt != null ? lt.getCode() : null)
                    .isPaid(lt != null ? lt.getIsPaid() : null)
                    .allocatedDays(b.getAllocatedDays())
                    .accruedDays(b.getAccruedDays())
                    .usedDays(b.getUsedDays())
                    .pendingDays(b.getPendingDays())
                    .carriedForwardDays(b.getCarriedForwardDays())
                    .build();
        }).toList();

        return LeaveRegisterReport.builder()
                .year(targetYear)
                .totalApplications(apps.size())
                .approvedCount(apps.stream().filter(a -> a.getStatus() == ApprovalStatus.APPROVED).count())
                .pendingCount(apps.stream().filter(a -> a.getStatus() == ApprovalStatus.PENDING).count())
                .rejectedCount(apps.stream().filter(a -> a.getStatus() == ApprovalStatus.REJECTED).count())
                .totalApprovedDays(totalApprovedDays)
                .totalLwpDays(totalLwpDays)
                .balances(rows)
                .build();
    }

    @Transactional(readOnly = true)
    public PayrollRegisterReport getPayrollRegister(Integer month, Integer year, UUID payrollRunId, UUID employeeId) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Generating payroll register report: companyId={}, month={}, year={}, runId={}",
                companyId, month, year, payrollRunId);

        Map<UUID, Employee> empMap = loadEmployeeMap(companyId);
        List<PayrollItem> items = loadPayrollItems(companyId, month, year, payrollRunId, employeeId);

        List<PayrollRegisterRow> rows = items.stream().map(i -> {
            Employee e = empMap.get(i.getEmployeeId());
            return PayrollRegisterRow.builder()
                    .payrollRunId(i.getPayrollRunId())
                    .employeeId(i.getEmployeeId())
                    .employeeCode(e != null ? e.getEmployeeCode() : null)
                    .employeeName(e != null ? e.getFullName() : null)
                    .grossEarnings(i.getGrossEarnings())
                    .totalDeductions(i.getTotalDeductions())
                    .advanceDeduction(i.getAdvanceDeduction())
                    .loanDeduction(i.getLoanDeduction())
                    .lwpDeduction(i.getLwpDeduction())
                    .netPay(i.getNetPay())
                    .paymentStatus(i.getPaymentStatus() != null ? i.getPaymentStatus().name() : null)
                    .build();
        }).toList();

        return PayrollRegisterReport.builder()
                .month(month)
                .year(year)
                .payrollRunId(payrollRunId)
                .employeeCount(rows.size())
                .totalGrossEarnings(sum(items, PayrollItem::getGrossEarnings))
                .totalDeductions(sum(items, PayrollItem::getTotalDeductions))
                .totalAdvanceDeduction(sum(items, PayrollItem::getAdvanceDeduction))
                .totalLoanDeduction(sum(items, PayrollItem::getLoanDeduction))
                .totalLwpDeduction(sum(items, PayrollItem::getLwpDeduction))
                .totalNetPay(sum(items, PayrollItem::getNetPay))
                .items(rows)
                .build();
    }

    @Transactional(readOnly = true)
    public StatutorySummaryReport getStatutorySummary(Integer month, Integer year, UUID payrollRunId, String ruleType) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Generating statutory summary report: companyId={}, ruleType={}, month={}, year={}",
                companyId, ruleType, month, year);
        List<PayrollItem> items = loadPayrollItems(companyId, month, year, payrollRunId, null);

        return StatutorySummaryReport.builder()
                .month(month)
                .year(year)
                .payrollRunId(payrollRunId)
                .ruleType(ruleType != null ? ruleType : "ALL")
                .employeeCount(items.size())
                .pfEmployeeTotal(sum(items, PayrollItem::getPfDeduction))
                .pfEmployerTotal(sum(items, PayrollItem::getEmployerPfContribution))
                .esiEmployeeTotal(sum(items, PayrollItem::getEsiDeduction))
                .esiEmployerTotal(sum(items, PayrollItem::getEmployerEsiContribution))
                .ptTotal(sum(items, PayrollItem::getPtDeduction))
                .tdsTotal(sum(items, PayrollItem::getTdsDeduction))
                .lwfEmployeeTotal(sum(items, PayrollItem::getLwfEmployeeDeduction))
                .lwfEmployerTotal(sum(items, PayrollItem::getLwfEmployerContribution))
                .gratuityAccrualTotal(sum(items, PayrollItem::getGratuityAccrual))
                .build();
    }

    private List<PayrollItem> loadPayrollItems(UUID companyId, Integer month, Integer year,
                                               UUID payrollRunId, UUID employeeId) {
        List<UUID> runIds;
        if (payrollRunId != null) {
            runIds = List.of(payrollRunId);
        } else {
            runIds = payrollRunRepository.findAllByCompanyIdAndIsDeletedFalse(companyId).stream()
                    .filter(r -> month == null || month.equals(r.getPayrollMonth()))
                    .filter(r -> year == null || year.equals(r.getPayrollYear()))
                    .map(PayrollRun::getId)
                    .toList();
        }
        List<PayrollItem> items = new ArrayList<>();
        for (UUID rid : runIds) {
            items.addAll(payrollItemRepository.findAllByCompanyIdAndPayrollRunIdAndIsDeletedFalse(companyId, rid));
        }
        if (employeeId != null) {
            return items.stream().filter(i -> employeeId.equals(i.getEmployeeId())).toList();
        }
        return items;
    }

    private Map<UUID, Employee> loadEmployeeMap(UUID companyId) {
        return employeeRepository.findAllByCompanyIdAndIsDeletedFalse(companyId).stream()
                .collect(Collectors.toMap(Employee::getId, e -> e, (a, b) -> a));
    }

    private LeaveType resolveLeaveType(UUID companyId, UUID leaveTypeId, Map<UUID, LeaveType> cache) {
        if (leaveTypeId == null) return null;
        return cache.computeIfAbsent(leaveTypeId, id ->
                leaveTypeRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId).orElse(null));
    }

    private BigDecimal sum(List<PayrollItem> items, java.util.function.Function<PayrollItem, BigDecimal> getter) {
        return items.stream().map(getter).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
