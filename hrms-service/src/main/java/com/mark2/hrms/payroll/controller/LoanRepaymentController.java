package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.LoanRepaymentRequest;
import com.mark2.hrms.payroll.dto.response.LoanRepaymentResponse;
import com.mark2.hrms.payroll.service.LoanRepaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/loan-repayments")
@RequiredArgsConstructor
public class LoanRepaymentController {

    private final LoanRepaymentService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LoanRepaymentResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Loan repayments retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LoanRepaymentResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Loan repayment retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LoanRepaymentResponse>> create(
            @Valid @RequestBody DataRequest<LoanRepaymentRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Loan repayment created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LoanRepaymentResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<LoanRepaymentRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Loan repayment updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Loan repayment deleted successfully"));
    }
}
