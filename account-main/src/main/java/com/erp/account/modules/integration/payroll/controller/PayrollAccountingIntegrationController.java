package com.erp.account.modules.integration.payroll.controller;

import com.erp.account.common.dto.response.ApiResponse;
import com.erp.account.modules.integration.payroll.dto.PayrollJournalRequest;
import com.erp.account.modules.integration.payroll.dto.PayrollJournalResponse;
import com.erp.account.modules.integration.payroll.service.PayrollAccountingIntegrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account/integration/payroll")
@RequiredArgsConstructor
public class PayrollAccountingIntegrationController {

    private final PayrollAccountingIntegrationService service;

    @PostMapping("/journals")
    public ResponseEntity<ApiResponse<PayrollJournalResponse>> postJournal(
            @Valid @RequestBody PayrollJournalRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.post(request),
                "Payroll journal posted successfully"));
    }
}
