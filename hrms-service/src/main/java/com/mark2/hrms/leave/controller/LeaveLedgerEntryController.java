package com.mark2.hrms.leave.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.leave.dto.request.LeaveLedgerEntryRequest;
import com.mark2.hrms.leave.dto.response.LeaveLedgerEntryResponse;
import com.mark2.hrms.leave.service.LeaveLedgerEntryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave-ledger-entries")
@RequiredArgsConstructor
public class LeaveLedgerEntryController {

    private final LeaveLedgerEntryService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LeaveLedgerEntryResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Leave ledger entries retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LeaveLedgerEntryResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Leave ledger entry retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveLedgerEntryResponse>> create(
            @Valid @RequestBody DataRequest<LeaveLedgerEntryRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Leave ledger entry created successfully"));
    }
}
