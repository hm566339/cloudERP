package com.mark2.hrms.employee.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.employee.dto.request.EmployeeEmploymentHistoryRequest;
import com.mark2.hrms.employee.dto.response.EmployeeEmploymentHistoryResponse;
import com.mark2.hrms.employee.service.EmployeeEmploymentHistoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/employment-history")
@RequiredArgsConstructor
public class EmployeeEmploymentHistoryController {

    private final EmployeeEmploymentHistoryService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeEmploymentHistoryResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Employment history retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeEmploymentHistoryResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Employment history retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeEmploymentHistoryResponse>> create(
            @Valid @RequestBody DataRequest<EmployeeEmploymentHistoryRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Employment history created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeEmploymentHistoryResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeEmploymentHistoryRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Employment history updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Employment history deleted successfully"));
    }
}
