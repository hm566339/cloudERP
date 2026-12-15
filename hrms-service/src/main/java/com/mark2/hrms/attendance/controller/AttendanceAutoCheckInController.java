package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.AutoCheckInRequest;
import com.mark2.hrms.attendance.dto.response.AutoCheckInResponse;
import com.mark2.hrms.attendance.service.AutoCheckInService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.config.security.CurrentUserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hr/attendance")
@RequiredArgsConstructor
public class AttendanceAutoCheckInController {

    private final AutoCheckInService autoCheckInService;

    @PostMapping("/auto-checkin")
    public ResponseEntity<ApiResponse<AutoCheckInResponse>> autoCheckIn(
            @RequestBody(required = false) DataRequest<AutoCheckInRequest> request) {
        AutoCheckInResponse result = autoCheckInService.autoCheckInForUser(
                CompanyContextHolder.getCompanyId(),
                CurrentUserContext.getUserId(),
                CurrentUserContext.getUsername(),
                request != null ? request.getData() : null
        );
        return ResponseEntity.ok(ApiResponse.ok(result, "Auto check-in processed"));
    }

    @PostMapping("/auto-checkout")
    public ResponseEntity<ApiResponse<AutoCheckInResponse>> autoCheckOut(
            @RequestBody(required = false) DataRequest<AutoCheckInRequest> request) {
        AutoCheckInResponse result = autoCheckInService.autoCheckOutForUser(
                CompanyContextHolder.getCompanyId(),
                CurrentUserContext.getUserId(),
                CurrentUserContext.getUsername(),
                request != null ? request.getData() : null
        );
        return ResponseEntity.ok(ApiResponse.ok(result, "Auto check-out processed"));
    }
}
