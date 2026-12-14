package com.mark2.hrms.org.controller;

import com.mark2.hrms.common.code.ApiIdempotencyService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.org.dto.request.BranchRequest;
import com.mark2.hrms.org.dto.response.BranchResponse;
import com.mark2.hrms.org.service.BranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/branches")
@RequiredArgsConstructor
public class BranchController {

    private final BranchService service;
    private final ApiIdempotencyService idempotencyService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BranchResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Branches retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BranchResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Branch retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BranchResponse>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody DataRequest<BranchRequest> request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        ApiResponse<BranchResponse> body = idempotencyService.execute(
                companyId,
                idempotencyKey,
                "POST:/api/hr/branches",
                BranchResponse.class,
                () -> ApiResponse.created(service.create(request.getData()), "Branch created successfully"));
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BranchResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<BranchRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Branch updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Branch deleted successfully"));
    }
}
