package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.EmployeeBiometricMappingRequest;
import com.mark2.hrms.attendance.dto.response.EmployeeBiometricMappingResponse;
import com.mark2.hrms.attendance.service.EmployeeBiometricMappingService;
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
@RequestMapping("/api/hr/biometric-mappings")
@RequiredArgsConstructor
public class EmployeeBiometricMappingController {

    private final EmployeeBiometricMappingService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeBiometricMappingResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Biometric mappings retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeBiometricMappingResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Biometric mapping retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeBiometricMappingResponse>> create(
            @Valid @RequestBody DataRequest<EmployeeBiometricMappingRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Biometric mapping created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeBiometricMappingResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeBiometricMappingRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Biometric mapping updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Biometric mapping deleted successfully"));
    }
}
