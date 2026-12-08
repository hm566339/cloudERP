package com.mark2.hrms.employee.controller;

import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.employee.dto.request.EmployeeEmergencyContactRequest;
import com.mark2.hrms.employee.dto.response.EmployeeEmergencyContactResponse;
import com.mark2.hrms.employee.service.EmployeeEmergencyContactService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/emergency-contacts")
@RequiredArgsConstructor
public class EmployeeEmergencyContactController {

    private final EmployeeEmergencyContactService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeEmergencyContactResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Emergency contacts retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeEmergencyContactResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Emergency contact retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeEmergencyContactResponse>> create(
            @Valid @RequestBody DataRequest<EmployeeEmergencyContactRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Emergency contact created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeEmergencyContactResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<EmployeeEmergencyContactRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Emergency contact updated successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Emergency contact deleted successfully"));
    }
}
