package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.payroll.dto.request.StatutoryRuleConfigRequest;
import com.mark2.hrms.payroll.dto.response.StatutoryRuleConfigResponse;
import com.mark2.hrms.payroll.service.StatutoryRuleConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/statutory-rules")
@RequiredArgsConstructor
public class StatutoryRuleConfigController {

    private final StatutoryRuleConfigService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<StatutoryRuleConfigResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Statutory rule configs retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<StatutoryRuleConfigResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Statutory rule config retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<StatutoryRuleConfigResponse>> create(
            @Valid @RequestBody DataRequest<StatutoryRuleConfigRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Statutory rule config created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<StatutoryRuleConfigResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<StatutoryRuleConfigRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Statutory rule config updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Statutory rule config deleted successfully"));
    }
}
