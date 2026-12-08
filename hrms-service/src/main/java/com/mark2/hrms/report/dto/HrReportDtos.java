package com.mark2.hrms.report.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class HrReportDtos {

    private HrReportDtos() {}

    @Data @Builder
    public static class AttendanceSummaryReport {
        private LocalDate fromDate;
        private LocalDate toDate;
        private int totalRecords;
        private long presentCount;
        private long absentCount;
        private long halfDayCount;
        private long lateCount;
        private long leaveCount;
        private BigDecimal totalWorkingHours;
        private BigDecimal totalOvertimeHours;
        private List<AttendanceEmployeeSummary> employees;
    }

    @Data @Builder
    public static class AttendanceEmployeeSummary {
        private UUID employeeId;
        private String employeeCode;
        private String employeeName;
        private long presentDays;
        private long absentDays;
        private long halfDays;
        private long lateDays;
        private BigDecimal workingHours;
        private BigDecimal overtimeHours;
    }

    @Data @Builder
    public static class LeaveRegisterReport {
        private Integer year;
        private int totalApplications;
        private long approvedCount;
        private long pendingCount;
        private long rejectedCount;
        private BigDecimal totalApprovedDays;
        private BigDecimal totalLwpDays;
        private List<LeaveBalanceRow> balances;
    }

    @Data @Builder
    public static class LeaveBalanceRow {
        private UUID employeeId;
        private String employeeCode;
        private String employeeName;
        private UUID leaveTypeId;
        private String leaveTypeCode;
        private Boolean isPaid;
        private BigDecimal allocatedDays;
        private BigDecimal accruedDays;
        private BigDecimal usedDays;
        private BigDecimal pendingDays;
        private BigDecimal carriedForwardDays;
    }

    @Data @Builder
    public static class PayrollRegisterReport {
        private Integer month;
        private Integer year;
        private UUID payrollRunId;
        private int employeeCount;
        private BigDecimal totalGrossEarnings;
        private BigDecimal totalDeductions;
        private BigDecimal totalAdvanceDeduction;
        private BigDecimal totalLoanDeduction;
        private BigDecimal totalLwpDeduction;
        private BigDecimal totalNetPay;
        private List<PayrollRegisterRow> items;
    }

    @Data @Builder
    public static class PayrollRegisterRow {
        private UUID payrollRunId;
        private UUID employeeId;
        private String employeeCode;
        private String employeeName;
        private BigDecimal grossEarnings;
        private BigDecimal totalDeductions;
        private BigDecimal advanceDeduction;
        private BigDecimal loanDeduction;
        private BigDecimal lwpDeduction;
        private BigDecimal netPay;
        private String paymentStatus;
    }

    @Data @Builder
    public static class StatutorySummaryReport {
        private Integer month;
        private Integer year;
        private UUID payrollRunId;
        private String ruleType;
        private int employeeCount;
        private BigDecimal pfEmployeeTotal;
        private BigDecimal pfEmployerTotal;
        private BigDecimal esiEmployeeTotal;
        private BigDecimal esiEmployerTotal;
        private BigDecimal ptTotal;
        private BigDecimal tdsTotal;
        private BigDecimal lwfEmployeeTotal;
        private BigDecimal lwfEmployerTotal;
        private BigDecimal gratuityAccrualTotal;
    }
}
