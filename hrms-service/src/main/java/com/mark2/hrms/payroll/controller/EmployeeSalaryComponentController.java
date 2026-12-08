package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.EmployeeSalaryComponentRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeSalaryComponentResponse;
import com.mark2.hrms.payroll.service.EmployeeSalaryComponentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/employee-salary-components")
@RequiredArgsConstructor
public class EmployeeSalaryComponentController {

    private final EmployeeSalaryComponentService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeSalaryComponentResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Employee salary components retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeSalaryComponentResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Employee salary component retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeSalaryComponentResponse>> create(
            @Valid @RequestBody DataRequest<EmployeeSalaryComponentRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Employee salary component created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeSalaryComponentResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeSalaryComponentRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Employee salary component updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Employee salary component deleted successfully"));
    }
}
