package com.mark2.hrms.org.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.DesignationRequest;
import com.mark2.hrms.org.dto.response.DesignationResponse;
import com.mark2.hrms.org.entity.Designation;
import com.mark2.hrms.org.mapper.DesignationMapper;
import com.mark2.hrms.org.repository.DesignationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DesignationService {

    private final DesignationRepository repository;
    private final DesignationMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<DesignationResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing designations companyId={} page={} size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DesignationResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching designation id={} companyId={}", id, companyId);
        Designation entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public DesignationResponse create(DesignationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        Designation saved = codeGenerator.executeWithSavepointRetry(isAuto, "Designation", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.DESIGNATION, request.getCode(), request.getAutoGenerateCode(), null);
            if (!isAuto && repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, resolvedCode)) {
                log.warn("Duplicate designation code={} companyId={}", resolvedCode, companyId);
                throw new ConflictException("Designation code already exists: " + resolvedCode);
            }
            Designation entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            if (entity.getGradeLevel() == null) {
                entity.setGradeLevel(1);
            }
            if (entity.getIsActive() == null) {
                entity.setIsActive(true);
            }
            return repository.saveAndFlush(entity);
        });
        log.info("Created designation id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public DesignationResponse update(UUID id, DesignationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Designation entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found: " + id));
        String immutableCode = entity.getCode();
        Integer previousGradeLevel = entity.getGradeLevel();
        Boolean previousIsActive = entity.getIsActive();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        if (entity.getGradeLevel() == null) {
            entity.setGradeLevel(previousGradeLevel != null ? previousGradeLevel : 1);
        }
        if (entity.getIsActive() == null) {
            entity.setIsActive(previousIsActive != null ? previousIsActive : true);
        }
        Designation saved = repository.save(entity);
        log.info("Updated designation id={} companyId={}", saved.getId(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Designation entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted designation id={} companyId={}", id, companyId);
    }
}
