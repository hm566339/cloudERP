package com.mark2.hrms.org.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.org.dto.request.HrCompanySettingsRequest;
import com.mark2.hrms.org.dto.response.HrCompanySettingsResponse;
import com.mark2.hrms.org.service.HrCompanySettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/hr/company-settings")
@RequiredArgsConstructor
public class HrCompanySettingsController {

    private final HrCompanySettingsService service;

    @GetMapping
    public ResponseEntity<ApiResponse<HrCompanySettingsResponse>> getCurrent() {
        return ResponseEntity.ok(ApiResponse.ok(service.getCurrent(), "Company settings retrieved successfully"));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<HrCompanySettingsResponse>> upsert(
            @Valid @RequestBody DataRequest<HrCompanySettingsRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.upsert(request.getData()), "Company settings saved successfully"));
    }

    @PatchMapping("/default-shift/{shiftId}")
    public ResponseEntity<ApiResponse<HrCompanySettingsResponse>> assignPrimaryShift(@PathVariable UUID shiftId) {
        return ResponseEntity.ok(ApiResponse.ok(service.assignPrimaryShift(shiftId), "Primary shift assigned successfully"));
    }
}
