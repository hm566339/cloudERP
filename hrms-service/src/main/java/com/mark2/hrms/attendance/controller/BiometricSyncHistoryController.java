package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.BiometricSyncHistoryRequest;
import com.mark2.hrms.attendance.dto.response.BiometricSyncHistoryResponse;
import com.mark2.hrms.attendance.service.BiometricSyncHistoryService;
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
@RequestMapping("/api/hr/biometric-sync-history")
@RequiredArgsConstructor
public class BiometricSyncHistoryController {

    private final BiometricSyncHistoryService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BiometricSyncHistoryResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Biometric sync history retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BiometricSyncHistoryResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Biometric sync history retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BiometricSyncHistoryResponse>> create(
            @Valid @RequestBody DataRequest<BiometricSyncHistoryRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Biometric sync history recorded successfully"));
    }
}
