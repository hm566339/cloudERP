package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.OvertimeRecordRequest;
import com.mark2.hrms.payroll.dto.response.OvertimeRecordResponse;
import com.mark2.hrms.payroll.service.OvertimeRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/overtime-records")
@RequiredArgsConstructor
public class OvertimeRecordController {

    private final OvertimeRecordService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<OvertimeRecordResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Overtime records retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OvertimeRecordResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Overtime record retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OvertimeRecordResponse>> create(
            @Valid @RequestBody DataRequest<OvertimeRecordRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Overtime record created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<OvertimeRecordResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<OvertimeRecordRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Overtime record updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Overtime record deleted successfully"));
    }
}
