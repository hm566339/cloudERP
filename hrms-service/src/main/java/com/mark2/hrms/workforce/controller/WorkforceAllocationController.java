package com.mark2.hrms.workforce.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.workforce.dto.request.WorkforceAllocationRequest;
import com.mark2.hrms.workforce.dto.response.WorkforceAllocationResponse;
import com.mark2.hrms.workforce.service.WorkforceAllocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/workforce-allocations")
@RequiredArgsConstructor
public class WorkforceAllocationController {

    private final WorkforceAllocationService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkforceAllocationResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Workforce allocations retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WorkforceAllocationResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Workforce allocation retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkforceAllocationResponse>> create(
            @Valid @RequestBody DataRequest<WorkforceAllocationRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Workforce allocation created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<WorkforceAllocationResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<WorkforceAllocationRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Workforce allocation updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Workforce allocation deleted successfully"));
    }
}
