package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.SalaryStructureRequest;
import com.mark2.hrms.payroll.dto.response.SalaryStructureResponse;
import com.mark2.hrms.payroll.service.SalaryStructureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/salary-structures")
@RequiredArgsConstructor
public class SalaryStructureController {

    private final SalaryStructureService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SalaryStructureResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Salary structures retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryStructureResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Salary structure retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SalaryStructureResponse>> create(
            @Valid @RequestBody DataRequest<SalaryStructureRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Salary structure created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryStructureResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<SalaryStructureRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Salary structure updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Salary structure deleted successfully"));
    }
}
