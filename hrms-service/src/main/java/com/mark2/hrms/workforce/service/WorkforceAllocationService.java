package com.mark2.hrms.workforce.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.workforce.dto.request.WorkforceAllocationRequest;
import com.mark2.hrms.workforce.dto.response.WorkforceAllocationResponse;
import com.mark2.hrms.workforce.entity.WorkforceAllocation;
import com.mark2.hrms.workforce.mapper.WorkforceAllocationMapper;
import com.mark2.hrms.workforce.repository.WorkforceAllocationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkforceAllocationService {

    private final WorkforceAllocationRepository repository;
    private final WorkforceAllocationMapper mapper;

    @Transactional(readOnly = true)
    public Page<WorkforceAllocationResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing workforce allocations: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public WorkforceAllocationResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching workforce allocation: companyId={}, id={}", companyId, id);
        WorkforceAllocation entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workforce allocation not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public WorkforceAllocationResponse create(WorkforceAllocationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        WorkforceAllocation entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        WorkforceAllocation saved = repository.save(entity);
        log.info("Created workforce allocation: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public WorkforceAllocationResponse update(UUID id, WorkforceAllocationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching workforce allocation: companyId={}, id={}", companyId, id);
        WorkforceAllocation entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workforce allocation not found: " + id));
        mapper.updateEntity(request, entity);
        WorkforceAllocation saved = repository.save(entity);
        log.info("Updated workforce allocation: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching workforce allocation: companyId={}, id={}", companyId, id);
        WorkforceAllocation entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workforce allocation not found: " + id));
        repository.delete(entity);
        log.info("Deleted workforce allocation: companyId={}, id={}", companyId, id);
    }
}
