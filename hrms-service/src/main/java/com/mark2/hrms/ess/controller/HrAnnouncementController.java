package com.mark2.hrms.ess.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.ess.dto.request.HrAnnouncementRequest;
import com.mark2.hrms.ess.dto.response.HrAnnouncementResponse;
import com.mark2.hrms.ess.service.HrAnnouncementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/announcements")
@RequiredArgsConstructor
public class HrAnnouncementController {

    private final HrAnnouncementService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<HrAnnouncementResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "HR announcements retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<HrAnnouncementResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "HR announcement retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<HrAnnouncementResponse>> create(
            @Valid @RequestBody DataRequest<HrAnnouncementRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "HR announcement created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<HrAnnouncementResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<HrAnnouncementRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "HR announcement updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "HR announcement deleted successfully"));
    }
}
