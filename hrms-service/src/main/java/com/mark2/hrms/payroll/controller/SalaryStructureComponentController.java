package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.SalaryStructureComponentRequest;
import com.mark2.hrms.payroll.dto.response.SalaryStructureComponentResponse;
import com.mark2.hrms.payroll.service.SalaryStructureComponentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/salary-structure-components")
@RequiredArgsConstructor
public class SalaryStructureComponentController {

    private final SalaryStructureComponentService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SalaryStructureComponentResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Salary structure components retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryStructureComponentResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Salary structure component retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SalaryStructureComponentResponse>> create(
            @Valid @RequestBody DataRequest<SalaryStructureComponentRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Salary structure component created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryStructureComponentResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<SalaryStructureComponentRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Salary structure component updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Salary structure component deleted successfully"));
    }
}
