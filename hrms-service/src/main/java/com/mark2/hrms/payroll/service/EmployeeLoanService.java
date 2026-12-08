package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.EmployeeLoanRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeLoanResponse;
import com.mark2.hrms.payroll.entity.EmployeeLoan;
import com.mark2.hrms.payroll.mapper.EmployeeLoanMapper;
import com.mark2.hrms.payroll.repository.EmployeeLoanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeLoanService {

    private final EmployeeLoanRepository repository;
    private final EmployeeLoanMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeLoanResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee loans: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeLoanResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee loan: companyId={}, id={}", companyId, id);
        EmployeeLoan entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee loan not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeLoanResponse create(EmployeeLoanRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeLoan entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeLoan saved = repository.save(entity);
        log.info("Created employee loan: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeLoanResponse update(UUID id, EmployeeLoanRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee loan: companyId={}, id={}", companyId, id);
        EmployeeLoan entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee loan not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeLoan saved = repository.save(entity);
        log.info("Updated employee loan: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee loan: companyId={}, id={}", companyId, id);
        EmployeeLoan entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee loan not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted employee loan: companyId={}, id={}", companyId, id);
    }
}
