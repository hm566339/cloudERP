package com.mark2.hrms.common.code;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/codes")
@RequiredArgsConstructor
public class CodePreviewController {

    private final CodeGeneratorService codeGeneratorService;

    @GetMapping("/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> preview(
            @RequestParam CodeEntityType entityType,
            @RequestParam(required = false) String scopeHint) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        String previewCode = codeGeneratorService.previewNextCode(companyId, entityType, scopeHint);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of(
                        "entityType", entityType.name(),
                        "previewCode", previewCode,
                        "isFinal", false
                ),
                "Code preview generated successfully"));
    }
}
