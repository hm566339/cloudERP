package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.SalaryComponentRequest;
import com.mark2.hrms.payroll.dto.response.SalaryComponentResponse;
import com.mark2.hrms.payroll.entity.SalaryComponent;
import com.mark2.hrms.payroll.mapper.SalaryComponentMapper;
import com.mark2.hrms.payroll.repository.SalaryComponentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryComponentService {

    private final SalaryComponentRepository repository;
    private final SalaryComponentMapper mapper;

    @Transactional(readOnly = true)
    public Page<SalaryComponentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing salary components: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SalaryComponentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary component: companyId={}, id={}", companyId, id);
        SalaryComponent entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public SalaryComponentResponse create(SalaryComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        SalaryComponent entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        SalaryComponent saved = repository.save(entity);
        log.info("Created salary component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalaryComponentResponse update(UUID id, SalaryComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary component: companyId={}, id={}", companyId, id);
        SalaryComponent entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found: " + id));
        mapper.updateEntity(request, entity);
        SalaryComponent saved = repository.save(entity);
        log.info("Updated salary component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary component: companyId={}, id={}", companyId, id);
        SalaryComponent entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted salary component: companyId={}, id={}", companyId, id);
    }
}
