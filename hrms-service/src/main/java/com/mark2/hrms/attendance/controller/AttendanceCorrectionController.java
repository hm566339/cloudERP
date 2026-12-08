package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.AttendanceCorrectionRequest;
import com.mark2.hrms.attendance.dto.response.AttendanceCorrectionResponse;
import com.mark2.hrms.attendance.service.AttendanceCorrectionService;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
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
@RequestMapping("/api/hr/attendance-corrections")
@RequiredArgsConstructor
public class AttendanceCorrectionController {

    private final AttendanceCorrectionService service;
    private final HrWorkflowIntegrationService workflowService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AttendanceCorrectionResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Attendance corrections retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendanceCorrectionResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Attendance correction retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AttendanceCorrectionResponse>> create(
            @Valid @RequestBody DataRequest<AttendanceCorrectionRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Attendance correction created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AttendanceCorrectionResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<AttendanceCorrectionRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Attendance correction updated successfully"));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<WorkflowTransactionResult>> submit(
            @PathVariable UUID id,
            @RequestBody(required = false) DataRequest<String> comments) {
        String text = comments != null ? comments.getData() : null;
        return ResponseEntity.ok(ApiResponse.ok(workflowService.submitAttendanceCorrection(id, text),
                "Attendance correction submitted for approval"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Attendance correction deleted successfully"));
    }
}
