package com.mark2.hrms.report.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.report.dto.HrReportDtos.*;
import com.mark2.hrms.report.service.HrReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/reports")
@RequiredArgsConstructor
public class HrReportController {

    private final HrReportService reportService;

    @GetMapping("/attendance-summary")
    public ResponseEntity<ApiResponse<AttendanceSummaryReport>> attendanceSummary(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) UUID employeeId,
            @RequestParam(required = false) UUID departmentId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getAttendanceSummary(fromDate, toDate, employeeId, departmentId),
                "Attendance summary report generated"));
    }

    @GetMapping("/leave-register")
    public ResponseEntity<ApiResponse<LeaveRegisterReport>> leaveRegister(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID employeeId,
            @RequestParam(required = false) UUID leaveTypeId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getLeaveRegister(year, employeeId, leaveTypeId),
                "Leave register report generated"));
    }

    @GetMapping("/payroll-register")
    public ResponseEntity<ApiResponse<PayrollRegisterReport>> payrollRegister(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId,
            @RequestParam(required = false) UUID employeeId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getPayrollRegister(month, year, payrollRunId, employeeId),
                "Payroll register report generated"));
    }

    @GetMapping("/statutory-summary")
    public ResponseEntity<ApiResponse<StatutorySummaryReport>> statutorySummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getStatutorySummary(month, year, payrollRunId, "ALL"),
                "Statutory summary report generated"));
    }

    @GetMapping("/pf-summary")
    public ResponseEntity<ApiResponse<StatutorySummaryReport>> pfSummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getStatutorySummary(month, year, payrollRunId, "PF"),
                "PF summary report generated"));
    }

    @GetMapping("/esi-summary")
    public ResponseEntity<ApiResponse<StatutorySummaryReport>> esiSummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getStatutorySummary(month, year, payrollRunId, "ESI"),
                "ESI summary report generated"));
    }

    @GetMapping("/pt-summary")
    public ResponseEntity<ApiResponse<StatutorySummaryReport>> ptSummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getStatutorySummary(month, year, payrollRunId, "PROFESSIONAL_TAX"),
                "Professional tax summary report generated"));
    }

    @GetMapping("/tds-summary")
    public ResponseEntity<ApiResponse<StatutorySummaryReport>> tdsSummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID payrollRunId) {
        return ResponseEntity.ok(ApiResponse.ok(
                reportService.getStatutorySummary(month, year, payrollRunId, "TDS"),
                "TDS summary report generated"));
    }
}
