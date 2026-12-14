package com.mark2.hrms.org.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.BranchRequest;
import com.mark2.hrms.org.dto.response.BranchResponse;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.mapper.BranchMapper;
import com.mark2.hrms.org.repository.BranchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BranchService {

    private final BranchRepository repository;
    private final BranchMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<BranchResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing branches for companyId={} page={} size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BranchResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching branch id={} companyId={}", id, companyId);
        Branch entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public BranchResponse create(BranchRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        Branch saved = codeGenerator.executeWithSavepointRetry(isAuto, "Branch", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.BRANCH, request.getCode(), request.getAutoGenerateCode(), request.getCity());
            if (!isAuto && repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, resolvedCode)) {
                log.warn("Duplicate branch code={} for companyId={}", resolvedCode, companyId);
                throw new ConflictException("Branch code already exists: " + resolvedCode);
            }
            Branch entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            if (entity.getCountry() == null || entity.getCountry().isBlank()) {
                entity.setCountry("India");
            }
            if (entity.getTimezone() == null || entity.getTimezone().isBlank()) {
                entity.setTimezone("Asia/Kolkata");
            }
            if (entity.getGeofenceRadiusMeters() == null) {
                entity.setGeofenceRadiusMeters(150);
            }
            if (entity.getIsHeadOffice() == null) {
                entity.setIsHeadOffice(false);
            }
            if (entity.getIsActive() == null) {
                entity.setIsActive(true);
            }
            return repository.saveAndFlush(entity);
        });
        log.info("Created branch id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public BranchResponse update(UUID id, BranchRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Branch entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + id));
        String immutableCode = entity.getCode();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        Branch saved = repository.save(entity);
        log.info("Updated branch id={} companyId={}", saved.getId(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Branch entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted branch id={} companyId={}", id, companyId);
    }
}
