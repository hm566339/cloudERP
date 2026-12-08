package com.mark2.hrms.leave.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.leave.dto.request.LeaveBalanceRequest;
import com.mark2.hrms.leave.dto.response.LeaveBalanceResponse;
import com.mark2.hrms.leave.service.LeaveBalanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave-balances")
@RequiredArgsConstructor
public class LeaveBalanceController {

    private final LeaveBalanceService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LeaveBalanceResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Leave balances retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LeaveBalanceResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Leave balance retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveBalanceResponse>> create(
            @Valid @RequestBody DataRequest<LeaveBalanceRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Leave balance created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<LeaveBalanceResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<LeaveBalanceRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Leave balance updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Leave balance deleted successfully"));
    }
}
