package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.EmployeeLoanRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeLoanResponse;
import com.mark2.hrms.payroll.service.EmployeeLoanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/employee-loans")
@RequiredArgsConstructor
public class EmployeeLoanController {

    private final EmployeeLoanService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeLoanResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Employee loans retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeLoanResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Employee loan retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeLoanResponse>> create(
            @Valid @RequestBody DataRequest<EmployeeLoanRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Employee loan created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeLoanResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeLoanRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Employee loan updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Employee loan deleted successfully"));
    }
}
