package com.mark2.hrms.org.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.CostCenterRequest;
import com.mark2.hrms.org.dto.response.CostCenterResponse;
import com.mark2.hrms.org.entity.CostCenter;
import com.mark2.hrms.org.repository.CostCenterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CostCenterService {

    private final CostCenterRepository repository;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<CostCenterResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public CostCenterResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        CostCenter entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost center not found: " + id));
        return toResponse(entity);
    }

    @Transactional
    public CostCenterResponse create(CostCenterRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        CostCenter saved = codeGenerator.executeWithSavepointRetry(isAuto, "Cost center", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.COST_CENTER, request.getCode(), request.getAutoGenerateCode(), null);
            if (!isAuto && repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, resolvedCode)) {
                throw new ConflictException("Cost center code already exists: " + resolvedCode);
            }
            CostCenter entity = CostCenter.builder()
                    .code(resolvedCode)
                    .name(request.getName().trim())
                    .description(request.getDescription())
                    .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                    .build();
            entity.setCompanyId(companyId);
            return repository.saveAndFlush(entity);
        });
        log.info("Created cost center id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return toResponse(saved);
    }

    @Transactional
    public CostCenterResponse update(UUID id, CostCenterRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        CostCenter entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost center not found: " + id));
        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getIsActive() != null) {
            entity.setIsActive(request.getIsActive());
        }
        return toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        CostCenter entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost center not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
    }

    private CostCenterResponse toResponse(CostCenter e) {
        return CostCenterResponse.builder()
                .id(e.getId())
                .companyId(e.getCompanyId())
                .code(e.getCode())
                .name(e.getName())
                .description(e.getDescription())
                .isActive(e.getIsActive())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
