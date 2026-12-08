package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.BiometricDeviceRequest;
import com.mark2.hrms.attendance.dto.response.BiometricDeviceResponse;
import com.mark2.hrms.attendance.service.BiometricDeviceService;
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
@RequestMapping("/api/hr/biometric-devices")
@RequiredArgsConstructor
public class BiometricDeviceController {

    private final BiometricDeviceService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BiometricDeviceResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Biometric devices retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BiometricDeviceResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Biometric device retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BiometricDeviceResponse>> create(
            @Valid @RequestBody DataRequest<BiometricDeviceRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Biometric device created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BiometricDeviceResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<BiometricDeviceRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Biometric device updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Biometric device deleted successfully"));
    }
}
