package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.SalaryComponentRequest;
import com.mark2.hrms.payroll.dto.response.SalaryComponentResponse;
import com.mark2.hrms.payroll.service.SalaryComponentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/salary-components")
@RequiredArgsConstructor
public class SalaryComponentController {

    private final SalaryComponentService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SalaryComponentResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Salary components retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryComponentResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Salary component retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SalaryComponentResponse>> create(
            @Valid @RequestBody DataRequest<SalaryComponentRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Salary component created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryComponentResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<SalaryComponentRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Salary component updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Salary component deleted successfully"));
    }
}
