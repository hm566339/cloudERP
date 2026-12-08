package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.PayrollItemRequest;
import com.mark2.hrms.payroll.dto.response.PayrollItemResponse;
import com.mark2.hrms.payroll.service.PayrollItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll-items")
@RequiredArgsConstructor
public class PayrollItemController {

    private final PayrollItemService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PayrollItemResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Payroll items retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollItemResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Payroll item retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PayrollItemResponse>> create(
            @Valid @RequestBody DataRequest<PayrollItemRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Payroll item created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollItemResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<PayrollItemRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Payroll item updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Payroll item deleted successfully"));
    }
}
