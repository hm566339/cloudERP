package com.mark2.hrms.employee.controller;

import com.mark2.hrms.common.code.ApiIdempotencyService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.employee.dto.request.EmployeeRequest;
import com.mark2.hrms.employee.dto.response.EmployeeResponse;
import com.mark2.hrms.employee.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService service;
    private final ApiIdempotencyService idempotencyService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Employees retrieved successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<EmployeeResponse>> getMe() {
        return ResponseEntity.ok(ApiResponse.ok(service.getCurrentEmployee(), "Current employee profile retrieved"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Employee retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody DataRequest<EmployeeRequest> request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        ApiResponse<EmployeeResponse> body = idempotencyService.execute(
                companyId,
                idempotencyKey,
                "POST:/api/hr/employees",
                EmployeeResponse.class,
                () -> ApiResponse.created(service.create(request.getData()), "Employee created successfully"));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Employee updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Employee deleted successfully"));
    }
}
