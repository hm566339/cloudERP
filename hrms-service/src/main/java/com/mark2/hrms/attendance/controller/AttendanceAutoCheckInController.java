package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.response.AutoCheckInResponse;
import com.mark2.hrms.attendance.service.AutoCheckInService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.config.security.CurrentUserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hr/attendance")
@RequiredArgsConstructor
public class AttendanceAutoCheckInController {

    private final AutoCheckInService autoCheckInService;

    @PostMapping("/auto-checkin")
    public ResponseEntity<ApiResponse<AutoCheckInResponse>> autoCheckIn() {
        AutoCheckInResponse result = autoCheckInService.autoCheckInForUser(
                CompanyContextHolder.getCompanyId(),
                CurrentUserContext.getUserId(),
                CurrentUserContext.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.ok(result, "Auto check-in processed"));
    }
}
