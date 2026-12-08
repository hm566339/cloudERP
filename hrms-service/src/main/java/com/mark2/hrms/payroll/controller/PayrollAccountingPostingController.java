package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.PayrollAccountingPostingRequest;
import com.mark2.hrms.payroll.dto.response.PayrollAccountingPostingResponse;
import com.mark2.hrms.payroll.service.PayrollAccountingOrchestrator;
import com.mark2.hrms.payroll.service.PayrollAccountingPostingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/accounting-postings")
@RequiredArgsConstructor
public class PayrollAccountingPostingController {

    private final PayrollAccountingPostingService service;
    private final PayrollAccountingOrchestrator orchestrator;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PayrollAccountingPostingResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Payroll accounting postings retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollAccountingPostingResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Payroll accounting posting retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PayrollAccountingPostingResponse>> create(
            @Valid @RequestBody DataRequest<PayrollAccountingPostingRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Payroll accounting posting created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PayrollAccountingPostingResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<PayrollAccountingPostingRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Payroll accounting posting updated successfully"));
    }

    @PostMapping("/post-run/{payrollRunId}")
    public ResponseEntity<ApiResponse<PayrollAccountingPostingResponse>> postRun(
            @PathVariable UUID payrollRunId,
            @RequestParam(defaultValue = "INR") String currencyCode) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(orchestrator.queueOriginalPosting(payrollRunId, currencyCode),
                        "Payroll accounting posting queued"));
    }

    @PostMapping("/{id}/reverse")
    public ResponseEntity<ApiResponse<PayrollAccountingPostingResponse>> reverse(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> reasonRequest) {
        String reason = reasonRequest != null ? reasonRequest.getData() : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(orchestrator.queueReversalPosting(id, reason),
                        "Payroll accounting reversal queued"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Payroll accounting posting deleted successfully"));
    }
}
