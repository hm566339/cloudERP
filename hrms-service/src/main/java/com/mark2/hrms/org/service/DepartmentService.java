package com.mark2.hrms.org.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.DepartmentRequest;
import com.mark2.hrms.org.dto.response.DepartmentResponse;
import com.mark2.hrms.org.entity.Department;
import com.mark2.hrms.org.mapper.DepartmentMapper;
import com.mark2.hrms.org.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DepartmentService {

    private final DepartmentRepository repository;
    private final DepartmentMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<DepartmentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing departments companyId={} page={} size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DepartmentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching department id={} companyId={}", id, companyId);
        Department entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        Department saved = codeGenerator.executeWithSavepointRetry(isAuto, "Department", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.DEPARTMENT, request.getCode(), request.getAutoGenerateCode(), null);
            if (!isAuto && repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, resolvedCode)) {
                log.warn("Duplicate department code={} companyId={}", resolvedCode, companyId);
                throw new ConflictException("Department code already exists: " + resolvedCode);
            }
            Department entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            return repository.saveAndFlush(entity);
        });
        log.info("Created department id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Department entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
        String immutableCode = entity.getCode();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        Department saved = repository.save(entity);
        log.info("Updated department id={} companyId={}", saved.getId(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Department entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted department id={} companyId={}", id, companyId);
    }
}
