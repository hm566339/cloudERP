package com.mark2.hrms.leave.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.leave.dto.request.LeavePolicyRequest;
import com.mark2.hrms.leave.dto.response.LeavePolicyResponse;
import com.mark2.hrms.leave.service.LeavePolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave-policies")
@RequiredArgsConstructor
public class LeavePolicyController {

    private final LeavePolicyService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LeavePolicyResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Leave policies retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LeavePolicyResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Leave policy retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeavePolicyResponse>> create(
            @Valid @RequestBody DataRequest<LeavePolicyRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Leave policy created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LeavePolicyResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<LeavePolicyRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Leave policy updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Leave policy deleted successfully"));
    }
}
