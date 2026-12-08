package com.mark2.hrms.org.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.org.dto.request.ShiftRequest;
import com.mark2.hrms.org.dto.response.ShiftResponse;
import com.mark2.hrms.org.service.ShiftService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/shifts")
@RequiredArgsConstructor
public class ShiftController {

    private final ShiftService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ShiftResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Shifts retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ShiftResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Shift retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ShiftResponse>> create(@Valid @RequestBody DataRequest<ShiftRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Shift created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ShiftResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<ShiftRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Shift updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Shift deleted successfully"));
    }
}
