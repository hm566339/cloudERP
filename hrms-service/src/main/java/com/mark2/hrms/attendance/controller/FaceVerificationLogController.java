package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.FaceVerificationLogRequest;
import com.mark2.hrms.attendance.dto.response.FaceVerificationLogResponse;
import com.mark2.hrms.attendance.service.FaceVerificationLogService;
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
@RequestMapping("/api/hr/face-verification-logs")
@RequiredArgsConstructor
public class FaceVerificationLogController {

    private final FaceVerificationLogService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FaceVerificationLogResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Face verification logs retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FaceVerificationLogResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Face verification log retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FaceVerificationLogResponse>> create(
            @Valid @RequestBody DataRequest<FaceVerificationLogRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Face verification log recorded successfully"));
    }
}
