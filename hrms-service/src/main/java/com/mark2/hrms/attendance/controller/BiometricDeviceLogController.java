package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.BiometricDeviceLogRequest;
import com.mark2.hrms.attendance.dto.response.BiometricDeviceLogResponse;
import com.mark2.hrms.attendance.service.BiometricDeviceLogService;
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
@RequestMapping("/api/hr/biometric-device-logs")
@RequiredArgsConstructor
public class BiometricDeviceLogController {

    private final BiometricDeviceLogService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BiometricDeviceLogResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Biometric device logs retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BiometricDeviceLogResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Biometric device log retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BiometricDeviceLogResponse>> create(
            @Valid @RequestBody DataRequest<BiometricDeviceLogRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Biometric device log recorded successfully"));
    }
}
