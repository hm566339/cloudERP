package com.erp.manufacturing.bom.controller;

import com.erp.manufacturing.bom.dto.request.BomCreateRequest;
import com.erp.manufacturing.bom.dto.request.BomUpdateRequest;
import com.erp.manufacturing.bom.dto.response.BomResponse;
import com.erp.manufacturing.bom.mapper.BomMapper;
import com.erp.manufacturing.bom.service.BomService;
import com.erp.manufacturing.security.annotation.RequireFeature;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/manufacturing/boms", "/api/boms"})
@RequireFeature("MANUFACTURING")
public class BomController {
    private final BomService service;
    private final BomMapper mapper;

    public BomController(BomService service, BomMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<BomResponse> create(@Valid @RequestBody BomCreateRequest request) {
        return ResponseEntity.ok(service.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BomResponse> update(@PathVariable UUID id, @Valid @RequestBody BomUpdateRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BomResponse> getById(@PathVariable UUID id) {
        return service.getById(id).map(mapper::toResponse).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping
    public List<BomResponse> getAll() {
        return service.getAll().stream().map(mapper::toResponse).toList();
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<BomResponse> submit(@PathVariable UUID id,
            @RequestBody(required = false) java.util.Map<String, String> payload) {
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        String comments = payload != null ? payload.get("comments") : null;
        return ResponseEntity.ok(service.submitForApproval(id, companyId, comments));
    }

    @PostMapping("/{id}/submit-for-approval")
    public ResponseEntity<BomResponse> submitForApproval(@PathVariable UUID id,
            @RequestBody(required = false) java.util.Map<String, String> payload) {
        return submit(id, payload);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/revisions")
    public ResponseEntity<List<com.erp.manufacturing.bom.dto.response.BomRevisionResponse>> getRevisions(@PathVariable UUID id) {
        return ResponseEntity.ok(service.getRevisions(id));
    }

    @GetMapping("/{id}/items")
    public ResponseEntity<List<com.erp.manufacturing.bom.dto.response.BomItemResponse>> getItems(@PathVariable UUID id) {
        return ResponseEntity.ok(service.getItems(id));
    }

    @PostMapping("/{id}/items")
    public ResponseEntity<com.erp.manufacturing.bom.dto.response.BomItemResponse> addItem(
            @PathVariable UUID id,
            @Valid @RequestBody com.erp.manufacturing.bom.dto.request.BomItemCreateRequest request) {
        return ResponseEntity.ok(service.addItem(id, request));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ResponseEntity<Void> deleteItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        service.deleteItem(id, itemId);
        return ResponseEntity.noContent().build();
    }
}
