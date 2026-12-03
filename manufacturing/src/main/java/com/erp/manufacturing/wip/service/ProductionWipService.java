package com.erp.manufacturing.wip.service;

import com.erp.manufacturing.wip.entity.ProductionWip;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductionWipService {
    Optional<ProductionWip> getById(UUID id);
    Optional<ProductionWip> getByIdAndCompanyId(UUID id, UUID companyId);
    List<ProductionWip> getAll();
    List<ProductionWip> getAllByCompanyId(UUID companyId);
    void delete(UUID id);
}
