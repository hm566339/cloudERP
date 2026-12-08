package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.AttendancePunchRequest;
import com.mark2.hrms.attendance.dto.response.AttendancePunchResponse;
import com.mark2.hrms.attendance.service.AttendancePunchService;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/attendance-punches")
@RequiredArgsConstructor
public class AttendancePunchController {

    private final AttendancePunchService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AttendancePunchResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Attendance punches retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendancePunchResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Attendance punch retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AttendancePunchResponse>> create(
            @Valid @RequestBody DataRequest<AttendancePunchRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Attendance punch recorded successfully"));
    }
}
