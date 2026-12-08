package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.EmployeeFaceProfileRequest;
import com.mark2.hrms.attendance.dto.response.EmployeeFaceProfileResponse;
import com.mark2.hrms.attendance.service.EmployeeFaceProfileService;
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
@RequestMapping("/api/hr/face-profiles")
@RequiredArgsConstructor
public class EmployeeFaceProfileController {

    private final EmployeeFaceProfileService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeFaceProfileResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Face profiles retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeFaceProfileResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Face profile retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeFaceProfileResponse>> enroll(
            @Valid @RequestBody DataRequest<EmployeeFaceProfileRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.enroll(request.getData()), "Face profile enrolled successfully"));
    }

    @PostMapping("/{id}/withdraw-consent")
    public ResponseEntity<ApiResponse<EmployeeFaceProfileResponse>> withdrawConsent(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> reasonRequest) {
        String reason = reasonRequest != null ? reasonRequest.getData() : "Consent withdrawn by employee";
        return ResponseEntity.ok(ApiResponse.ok(service.withdrawConsent(id, reason), "Biometric consent withdrawn successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Face profile deleted successfully"));
    }
}
