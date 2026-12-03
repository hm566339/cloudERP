package com.erp.manufacturing.wip.controller;

import com.erp.manufacturing.security.annotation.RequireFeature;
import com.erp.manufacturing.util.TenantUtils;
import com.erp.manufacturing.wip.entity.ProductionWip;
import com.erp.manufacturing.wip.service.ProductionWipService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/manufacturing/wip")
@RequireFeature("MANUFACTURING")
@RequiredArgsConstructor
public class ProductionWipController {

    private final ProductionWipService productionWipService;

    @GetMapping
    public ResponseEntity<List<ProductionWip>> getAllForCompany() {
        UUID companyId = TenantUtils.getCurrentCompanyId();
        return ResponseEntity.ok(productionWipService.getAllByCompanyId(companyId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductionWip> getById(@PathVariable UUID id) {
        UUID companyId = TenantUtils.getCurrentCompanyId();
        return productionWipService.getByIdAndCompanyId(id, companyId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
