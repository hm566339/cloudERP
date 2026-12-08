package com.mark2.hrms.leave.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.integration.workflow.HrWorkflowIntegrationService;
import com.mark2.hrms.integration.workflow.dto.WorkflowTransactionResult;
import com.mark2.hrms.leave.dto.request.LeaveApplicationRequest;
import com.mark2.hrms.leave.dto.response.LeaveApplicationResponse;
import com.mark2.hrms.leave.service.LeaveApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave-applications")
@RequiredArgsConstructor
public class LeaveApplicationController {

    private final LeaveApplicationService service;
    private final HrWorkflowIntegrationService workflowService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LeaveApplicationResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Leave applications retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LeaveApplicationResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Leave application retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveApplicationResponse>> create(
            @Valid @RequestBody DataRequest<LeaveApplicationRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Leave application created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LeaveApplicationResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<LeaveApplicationRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Leave application updated successfully"));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<WorkflowTransactionResult>> submit(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> comments) {
        String text = comments != null ? comments.getData() : null;
        return ResponseEntity.ok(ApiResponse.ok(workflowService.submitLeaveApplication(id, text),
                "Leave application submitted for approval"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Leave application deleted successfully"));
    }
}
