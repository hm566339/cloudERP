package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.FaceRecognitionCameraRequest;
import com.mark2.hrms.attendance.dto.response.FaceRecognitionCameraResponse;
import com.mark2.hrms.attendance.service.FaceRecognitionCameraService;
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
@RequestMapping("/api/hr/face-cameras")
@RequiredArgsConstructor
public class FaceRecognitionCameraController {

    private final FaceRecognitionCameraService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FaceRecognitionCameraResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Face recognition cameras retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FaceRecognitionCameraResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Face recognition camera retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FaceRecognitionCameraResponse>> create(
            @Valid @RequestBody DataRequest<FaceRecognitionCameraRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Face recognition camera created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FaceRecognitionCameraResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<FaceRecognitionCameraRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Face recognition camera updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Face recognition camera deleted successfully"));
    }
}
