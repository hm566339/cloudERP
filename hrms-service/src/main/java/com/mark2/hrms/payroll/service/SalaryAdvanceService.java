package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.SalaryAdvanceRequest;
import com.mark2.hrms.payroll.dto.response.SalaryAdvanceResponse;
import com.mark2.hrms.payroll.entity.SalaryAdvance;
import com.mark2.hrms.payroll.mapper.SalaryAdvanceMapper;
import com.mark2.hrms.payroll.repository.SalaryAdvanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryAdvanceService {

    private final SalaryAdvanceRepository repository;
    private final SalaryAdvanceMapper mapper;

    @Transactional(readOnly = true)
    public Page<SalaryAdvanceResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing salary advances: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SalaryAdvanceResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary advance: companyId={}, id={}", companyId, id);
        SalaryAdvance entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary advance not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public SalaryAdvanceResponse create(SalaryAdvanceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        SalaryAdvance entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        SalaryAdvance saved = repository.save(entity);
        log.info("Created salary advance: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalaryAdvanceResponse update(UUID id, SalaryAdvanceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary advance: companyId={}, id={}", companyId, id);
        SalaryAdvance entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary advance not found: " + id));
        mapper.updateEntity(request, entity);
        SalaryAdvance saved = repository.save(entity);
        log.info("Updated salary advance: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary advance: companyId={}, id={}", companyId, id);
        SalaryAdvance entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary advance not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted salary advance: companyId={}, id={}", companyId, id);
    }
}
