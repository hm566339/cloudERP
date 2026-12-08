package com.mark2.hrms.org.service;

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
        if (repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, request.getCode())) {
            log.warn("Duplicate branch code={} for companyId={}", request.getCode(), companyId);
            throw new ConflictException("Branch code already exists: " + request.getCode());
        }
        Branch entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        Branch saved = repository.save(entity);
        log.info("Created branch id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public BranchResponse update(UUID id, BranchRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Branch entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + id));
        mapper.updateEntity(request, entity);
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
