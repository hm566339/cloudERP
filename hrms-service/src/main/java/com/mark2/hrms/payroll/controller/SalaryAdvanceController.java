package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.integration.workflow.HrWorkflowIntegrationService;
import com.mark2.hrms.integration.workflow.dto.WorkflowTransactionResult;
import com.mark2.hrms.payroll.dto.request.SalaryAdvanceRequest;
import com.mark2.hrms.payroll.dto.response.SalaryAdvanceResponse;
import com.mark2.hrms.payroll.service.SalaryAdvanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/salary-advances")
@RequiredArgsConstructor
public class SalaryAdvanceController {

    private final SalaryAdvanceService service;
    private final HrWorkflowIntegrationService workflowService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SalaryAdvanceResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Salary advances retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryAdvanceResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Salary advance retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SalaryAdvanceResponse>> create(
            @Valid @RequestBody DataRequest<SalaryAdvanceRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Salary advance created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SalaryAdvanceResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<SalaryAdvanceRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Salary advance updated successfully"));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<WorkflowTransactionResult>> submit(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> comments) {
        String text = comments != null ? comments.getData() : null;
        return ResponseEntity.ok(ApiResponse.ok(workflowService.submitSalaryAdvance(id, text),
                "Salary advance submitted for approval"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Salary advance deleted successfully"));
    }
}
