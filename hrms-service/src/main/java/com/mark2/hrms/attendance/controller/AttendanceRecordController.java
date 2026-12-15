package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.AttendanceRecordRequest;
import com.mark2.hrms.attendance.dto.response.AttendanceRecordResponse;
import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.attendance.mapper.AttendanceRecordMapper;
import com.mark2.hrms.attendance.service.AttendanceEnrichmentHelper;
import com.mark2.hrms.attendance.service.AttendanceRecordService;
import com.mark2.hrms.attendance.service.AttendanceRollupService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/attendance-records")
@RequiredArgsConstructor
public class AttendanceRecordController {

    private final AttendanceRecordService service;
    private final AttendanceRollupService rollupService;
    private final AttendanceRecordMapper mapper;
    private final AttendanceEnrichmentHelper enrichmentHelper;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AttendanceRecordResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size, search), "Attendance records retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendanceRecordResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Attendance record retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AttendanceRecordResponse>> create(
            @Valid @RequestBody DataRequest<AttendanceRecordRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Attendance record created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendanceRecordResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<AttendanceRecordRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Attendance record updated successfully"));
    }

    @PostMapping("/rollup")
    public ResponseEntity<ApiResponse<AttendanceRecordResponse>> rollup(
            @RequestParam UUID employeeId,
            @RequestParam LocalDate workDate) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        AttendanceRecord record = rollupService.rollupAttendanceForDate(companyId, employeeId, workDate);
        return ResponseEntity.ok(ApiResponse.ok(
                enrichmentHelper.enrichRecord(companyId, mapper.toResponse(record)),
                "Attendance rolled up successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Attendance record deleted successfully"));
    }
}
