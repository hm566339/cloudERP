package com.mark2.hrms.org.service;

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
        if (repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, request.getCode())) {
            log.warn("Duplicate designation code={} companyId={}", request.getCode(), companyId);
            throw new ConflictException("Designation code already exists: " + request.getCode());
        }
        Designation entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        Designation saved = repository.save(entity);
        log.info("Created designation id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public DesignationResponse update(UUID id, DesignationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Designation entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found: " + id));
        mapper.updateEntity(request, entity);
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
