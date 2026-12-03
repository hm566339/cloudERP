package com.erp.manufacturing.bom.service;

import com.erp.manufacturing.bom.dto.request.BomCreateRequest;
import com.erp.manufacturing.bom.dto.request.BomUpdateRequest;
import com.erp.manufacturing.bom.dto.response.BomResponse;
import com.erp.manufacturing.bom.entity.Bom;
import com.erp.manufacturing.bom.mapper.BomMapper;
import com.erp.manufacturing.bom.repository.BomRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class BomServiceImpl implements BomService {
    private final BomRepository repository;
    private final BomMapper mapper;
    private final com.erp.manufacturing.workflow.client.WorkflowClient workflowClient;
    private final com.erp.manufacturing.bom.repository.BomRevisionRepository bomRevisionRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.manufacturing.bom.repository.BomItemRepository bomItemRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.manufacturing.bom.mapper.BomItemMapper bomItemMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.manufacturing.bom.mapper.BomRevisionMapper bomRevisionMapper;

    @org.springframework.beans.factory.annotation.Autowired
    public BomServiceImpl(BomRepository repository,
                          BomMapper mapper,
                          com.erp.manufacturing.workflow.client.WorkflowClient workflowClient,
                          com.erp.manufacturing.bom.repository.BomRevisionRepository bomRevisionRepository) {
        this.repository = repository;
        this.mapper = mapper;
        this.workflowClient = workflowClient;
        this.bomRevisionRepository = bomRevisionRepository;
    }

    public BomServiceImpl(BomRepository repository,
                          BomMapper mapper,
                          com.erp.manufacturing.workflow.client.WorkflowClient workflowClient) {
        this(repository, mapper, workflowClient, null);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public BomResponse create(BomCreateRequest request) {
        java.util.UUID companyId = com.erp.manufacturing.util.TenantUtils.resolveCompanyId(request.getCompanyId());
        Bom entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        entity.setIsDeleted(false);
        entity.setVersion(0L);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setCreatedBy(com.erp.manufacturing.util.TenantUtils.getCurrentUserId());
        if (entity.getStatus() == null) {
            entity.setStatus(com.erp.manufacturing.common.enums.BomStatus.DRAFT);
        }
        if (entity.getCurrentRevision() == null) {
            entity.setCurrentRevision(1);
        }
        Bom saved = repository.save(entity);

        if (bomRevisionRepository != null) {
            com.erp.manufacturing.bom.entity.BomRevision rev = com.erp.manufacturing.bom.entity.BomRevision.builder()
                    .companyId(companyId)
                    .bom(saved)
                    .revisionNumber(saved.getCurrentRevision())
                    .revisionLabel("Initial Revision")
                    .status(com.erp.manufacturing.common.enums.BomRevisionStatus.DRAFT)
                    .effectiveFrom(saved.getEffectiveFrom())
                    .effectiveTo(saved.getEffectiveTo())
                    .build();
            rev.setCreatedAt(now);
            rev.setUpdatedAt(now);
            rev.setIsDeleted(false);
            rev.setVersion(0L);
            rev.setCreatedBy(com.erp.manufacturing.util.TenantUtils.getCurrentUserId());
            bomRevisionRepository.save(rev);
        }

        com.erp.manufacturing.workflow.client.ManufacturingDomainEventHelper.publishDocumentEvent(
                workflowClient,
                saved.getCompanyId(),
                "BOM_CREATED",
                "BOM",
                saved.getId(),
                saved.getBomNumber(),
                saved.getFinishedProductId(),
                saved.getName(),
                saved.getBomNumber(),
                null,
                java.math.BigDecimal.ONE,
                null,
                saved.getStatus() != null ? saved.getStatus().name() : "DRAFT",
                null
        );

        return mapper.toResponse(saved);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public BomResponse update(UUID id, BomUpdateRequest request) {
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        Bom entity = (companyId != null ? repository.findByIdAndCompanyId(id, companyId) : repository.findById(id))
                .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM not found with ID: " + id));
        mapper.updateEntity(request, entity);
        entity.setUpdatedAt(java.time.LocalDateTime.now());
        entity.setUpdatedBy(com.erp.manufacturing.util.TenantUtils.getCurrentUserId());
        return mapper.toResponse(repository.save(entity));
    }

    @Override
    public Optional<Bom> getById(UUID id) {
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        if (companyId == null) {
            return repository.findById(id);
        }
        return repository.findByIdAndCompanyId(id, companyId);
    }

    @Override
    public List<Bom> getAll() {
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        if (companyId == null) {
            return repository.findAll();
        }
        return repository.findByCompanyId(companyId);
    }

    @Override
    public BomResponse submitForApproval(UUID id, UUID companyId, String comments) {
        UUID resolvedCompanyId = com.erp.manufacturing.util.TenantUtils.resolveCompanyId(companyId);
        Bom bom = repository.findByIdAndCompanyId(id, resolvedCompanyId)
                .orElseThrow(() -> new IllegalArgumentException("BOM not found with ID: " + id));

        if (bom.getStatus() != null && bom.getStatus() != com.erp.manufacturing.common.enums.BomStatus.DRAFT) {
            throw new IllegalStateException("BOM cannot be submitted from status: " + bom.getStatus());
        }

        workflowClient.submitWorkflow(
                resolvedCompanyId,
                "BOM",
                bom.getId(),
                bom.getBomNumber(),
                comments != null ? comments : "Submitted BOM for approval"
        );
        bom.setStatus(com.erp.manufacturing.common.enums.BomStatus.PENDING_APPROVAL);
        return mapper.toResponse(repository.save(bom));
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void delete(UUID id) {
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        Bom entity = (companyId != null ? repository.findByIdAndCompanyId(id, companyId) : repository.findById(id))
                .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM not found with ID: " + id));
        entity.setIsDeleted(true);
        entity.setUpdatedAt(java.time.LocalDateTime.now());
        repository.save(entity);
    }

    @Override
    public List<com.erp.manufacturing.bom.dto.response.BomRevisionResponse> getRevisions(UUID bomId) {
        if (bomRevisionRepository == null || bomRevisionMapper == null) {
            return java.util.Collections.emptyList();
        }
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        List<com.erp.manufacturing.bom.entity.BomRevision> revs =
                bomRevisionRepository.findAllByBom_IdAndCompanyId(bomId, companyId);
        return revs.stream().map(bomRevisionMapper::toResponse).toList();
    }

    @Override
    public List<com.erp.manufacturing.bom.dto.response.BomItemResponse> getItems(UUID bomId) {
        if (bomRevisionRepository == null || bomItemRepository == null || bomItemMapper == null) {
            return java.util.Collections.emptyList();
        }
        UUID companyId = com.erp.manufacturing.util.TenantUtils.getCurrentCompanyId();
        com.erp.manufacturing.bom.entity.Bom bom = (companyId != null ? repository.findByIdAndCompanyId(bomId, companyId) : repository.findById(bomId))
                .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM not found with ID: " + bomId));

        com.erp.manufacturing.bom.entity.BomRevision revision =
                bomRevisionRepository.findByCompanyIdAndBom_IdAndRevisionNumber(companyId, bomId, bom.getCurrentRevision())
                        .or(() -> bomRevisionRepository.findTopByCompanyIdAndBom_IdOrderByRevisionNumberDesc(companyId, bomId))
                        .orElse(null);

        if (revision == null) {
            return java.util.Collections.emptyList();
        }

        List<com.erp.manufacturing.bom.entity.BomItem> items =
                bomItemRepository.findAllByBomRevision_IdAndCompanyId(revision.getId(), companyId);
        return items.stream().filter(i -> !Boolean.TRUE.equals(i.getIsDeleted())).map(bomItemMapper::toResponse).toList();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public com.erp.manufacturing.bom.dto.response.BomItemResponse addItem(UUID bomId, com.erp.manufacturing.bom.dto.request.BomItemCreateRequest request) {
        if (bomRevisionRepository == null || bomItemRepository == null || bomItemMapper == null) {
            throw new IllegalStateException("BOM item repositories not configured");
        }
        UUID companyId = com.erp.manufacturing.util.TenantUtils.resolveCompanyId(request.getCompanyId());
        com.erp.manufacturing.bom.entity.Bom bom = (companyId != null ? repository.findByIdAndCompanyId(bomId, companyId) : repository.findById(bomId))
                .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM not found with ID: " + bomId));

        com.erp.manufacturing.bom.entity.BomRevision revision;
        if (request.getBomRevisionId() != null) {
            revision = bomRevisionRepository.findById(request.getBomRevisionId())
                    .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM Revision not found: " + request.getBomRevisionId()));
        } else {
            revision = bomRevisionRepository.findByCompanyIdAndBom_IdAndRevisionNumber(companyId, bomId, bom.getCurrentRevision())
                    .or(() -> bomRevisionRepository.findTopByCompanyIdAndBom_IdOrderByRevisionNumberDesc(companyId, bomId))
                    .orElseThrow(() -> new IllegalStateException("No active revision found for BOM: " + bomId));
        }

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        com.erp.manufacturing.bom.entity.BomItem item = com.erp.manufacturing.bom.entity.BomItem.builder()
                .companyId(companyId)
                .bomRevision(revision)
                .componentProductId(request.getComponentProductId())
                .quantity(request.getQuantity())
                .uomId(request.getUomId())
                .scrapPercentage(request.getScrapPercentage() != null ? request.getScrapPercentage() : java.math.BigDecimal.ZERO)
                .wastagePercentage(request.getWastagePercentage() != null ? request.getWastagePercentage() : java.math.BigDecimal.ZERO)
                .sequenceNo(request.getSequenceNo() != null ? request.getSequenceNo() : 1)
                .isOptional(Boolean.TRUE.equals(request.getIsOptional()))
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .notes(request.getNotes())
                .build();
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        item.setIsDeleted(false);
        item.setVersion(0L);
        item.setCreatedBy(com.erp.manufacturing.util.TenantUtils.getCurrentUserId());

        return bomItemMapper.toResponse(bomItemRepository.save(item));
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void deleteItem(UUID bomId, UUID itemId) {
        if (bomItemRepository == null) return;
        com.erp.manufacturing.bom.entity.BomItem item = bomItemRepository.findById(itemId)
                .orElseThrow(() -> new com.erp.manufacturing.common.exception.ResourceNotFoundException("BOM item not found: " + itemId));
        item.setIsDeleted(true);
        item.setUpdatedAt(java.time.LocalDateTime.now());
        bomItemRepository.save(item);
    }
}
