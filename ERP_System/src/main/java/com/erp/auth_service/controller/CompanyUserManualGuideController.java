package com.erp.auth_service.controller;

import com.erp.auth_service.dto.response.ResponseWrapper;
import com.erp.auth_service.dto.user_manual.UserManualTreeResponse;
import com.erp.auth_service.exception.ForbiddenException;
import com.erp.auth_service.security.RequestContext;
import com.erp.auth_service.service.UserManualService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/sso/user-manual/guide")
@RequiredArgsConstructor
public class CompanyUserManualGuideController {

    private final UserManualService userManualService;

    @GetMapping
    public ResponseEntity<ResponseWrapper<UserManualTreeResponse>> getCompanyGuide(
            @RequestParam(required = false) UUID companyId,
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId) {
        RequestContext.Context ctx = RequestContext.get();
        UUID effectiveCompanyId = companyId != null ? companyId
                : (headerCompanyId != null ? headerCompanyId : (ctx != null ? ctx.companyId() : null));
        if (effectiveCompanyId == null) {
            throw new ForbiddenException("Company context is required to view the User Manual Guide");
        }
        return ResponseEntity.ok(ResponseWrapper.success(userManualService.getCompanyGuideTree(effectiveCompanyId)));
    }
}
