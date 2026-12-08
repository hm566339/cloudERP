package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.PayrollItemComponentRequest;
import com.mark2.hrms.payroll.dto.response.PayrollItemComponentResponse;
import com.mark2.hrms.payroll.service.PayrollItemComponentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll-item-components")
@RequiredArgsConstructor
public class PayrollItemComponentController {

    private final PayrollItemComponentService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PayrollItemComponentResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Payroll item components retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollItemComponentResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Payroll item component retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PayrollItemComponentResponse>> create(
            @Valid @RequestBody DataRequest<PayrollItemComponentRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Payroll item component created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollItemComponentResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<PayrollItemComponentRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Payroll item component updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Payroll item component deleted successfully"));
    }
}
