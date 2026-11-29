package com.erp.manufacturing.bom.service;

import com.erp.manufacturing.bom.entity.Bom;
import com.erp.manufacturing.bom.dto.request.BomCreateRequest;
import com.erp.manufacturing.bom.dto.request.BomItemCreateRequest;
import com.erp.manufacturing.bom.dto.request.BomUpdateRequest;
import com.erp.manufacturing.bom.dto.response.BomResponse;
import com.erp.manufacturing.bom.dto.response.BomItemResponse;
import com.erp.manufacturing.bom.dto.response.BomRevisionResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BomService {
    BomResponse create(BomCreateRequest request);
    BomResponse update(UUID id, BomUpdateRequest request);
    Optional<Bom> getById(UUID id);
    List<Bom> getAll();
    BomResponse submitForApproval(UUID id, UUID companyId, String comments);
    void delete(UUID id);

    List<BomRevisionResponse> getRevisions(UUID bomId);
    List<BomItemResponse> getItems(UUID bomId);
    BomItemResponse addItem(UUID bomId, BomItemCreateRequest request);
    void deleteItem(UUID bomId, UUID itemId);
}
