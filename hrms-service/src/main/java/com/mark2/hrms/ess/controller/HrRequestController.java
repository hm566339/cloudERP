package com.mark2.hrms.ess.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.ess.dto.request.HrRequestRequest;
import com.mark2.hrms.ess.dto.response.HrRequestResponse;
import com.mark2.hrms.ess.service.HrRequestService;
import com.mark2.hrms.integration.workflow.HrWorkflowIntegrationService;
import com.mark2.hrms.integration.workflow.dto.WorkflowTransactionResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/requests")
@RequiredArgsConstructor
public class HrRequestController {

    private final HrRequestService service;
    private final HrWorkflowIntegrationService workflowService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<HrRequestResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "HR requests retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HrRequestResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "HR request retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<HrRequestResponse>> create(
            @Valid @RequestBody DataRequest<HrRequestRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "HR request created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<HrRequestResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<HrRequestRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "HR request updated successfully"));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<WorkflowTransactionResult>> submit(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> comments) {
        String text = comments != null ? comments.getData() : null;
        return ResponseEntity.ok(ApiResponse.ok(workflowService.submitHrRequest(id, text),
                "HR request submitted for approval"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "HR request deleted successfully"));
    }
}
