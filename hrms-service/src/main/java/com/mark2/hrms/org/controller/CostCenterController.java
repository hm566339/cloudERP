package com.mark2.hrms.org.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.org.dto.request.CostCenterRequest;
import com.mark2.hrms.org.dto.response.CostCenterResponse;
import com.mark2.hrms.org.service.CostCenterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/cost-centers")
@RequiredArgsConstructor
public class CostCenterController {

    private final CostCenterService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CostCenterResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "200") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Cost centers retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CostCenterResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Cost center retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CostCenterResponse>> create(@Valid @RequestBody DataRequest<CostCenterRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Cost center created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CostCenterResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<CostCenterRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Cost center updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Cost center deleted successfully"));
    }
}
