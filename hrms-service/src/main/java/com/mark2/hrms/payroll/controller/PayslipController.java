package com.mark2.hrms.payroll.controller;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.DataRequest;
import com.mark2.hrms.integration.notification.HrNotificationService;
import com.mark2.hrms.payroll.dto.request.PayslipRequest;
import com.mark2.hrms.payroll.dto.response.PayslipResponse;
import com.mark2.hrms.payroll.entity.Payslip;
import com.mark2.hrms.payroll.mapper.PayslipMapper;
import com.mark2.hrms.payroll.repository.PayslipRepository;
import com.mark2.hrms.payroll.service.PayslipPdfService;
import com.mark2.hrms.payroll.service.PayslipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payslips")
@RequiredArgsConstructor
public class PayslipController {

    private final PayslipService service;
    private final PayslipPdfService pdfService;
    private final PayslipRepository repository;
    private final PayslipMapper mapper;
    private final HrNotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PayslipResponse>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.paged(service.list(page, size), "Payslips retrieved successfully"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PayslipResponse>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(service.getById(id), "Payslip retrieved successfully"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PayslipResponse>> create(
            @Valid @RequestBody DataRequest<PayslipRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.create(request.getData()), "Payslip created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PayslipResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody DataRequest<PayslipRequest> request) {
        return ResponseEntity.ok(ApiResponse.ok(service.update(id, request.getData()), "Payslip updated successfully"));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean inline) {
        byte[] pdf = pdfService.generatePayslipPdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition((inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename("payslip-" + id + ".pdf")
                .build());
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    @PostMapping("/{id}/send-email")
    public ResponseEntity<ApiResponse<PayslipResponse>> sendEmail(@PathVariable UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Payslip payslip = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new com.mark2.hrms.common.web.ResourceNotFoundException("Payslip not found: " + id));
        notificationService.enqueuePayslipReady(payslip);
        payslip.setEmailedAt(OffsetDateTime.now());
        Payslip saved = repository.save(payslip);
        return ResponseEntity.ok(ApiResponse.ok(mapper.toResponse(saved), "Payslip email and notification queued"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Payslip deleted successfully"));
    }
}
