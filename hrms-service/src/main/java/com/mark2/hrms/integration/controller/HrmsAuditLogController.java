package com.mark2.hrms.integration.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.integration.dto.response.HrmsAuditLogResponse;
import com.mark2.hrms.integration.service.HrmsAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/audit-logs")
@RequiredArgsConstructor
public class HrmsAuditLogController {

    private final HrmsAuditLogService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<HrmsAuditLogResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String moduleName,
            @RequestParam(required = false) String entityName,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) OffsetDateTime from,
            @RequestParam(required = false) OffsetDateTime to) {
        String resolvedEntity = entityName != null ? entityName : entityType;
        String resolvedAction = actionType != null ? actionType : action;
        return ResponseEntity.ok(ApiResponse.paged(
                service.list(page, size, moduleName, resolvedEntity, entityId, resolvedAction, actorId, from, to),
                "HRMS audit logs retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HrmsAuditLogResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "HRMS audit log retrieved successfully"));
    }
}
