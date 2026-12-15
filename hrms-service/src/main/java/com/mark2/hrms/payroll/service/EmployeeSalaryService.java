package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.EmployeeSalaryRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeSalaryResponse;
import com.mark2.hrms.payroll.entity.EmployeeSalary;
import com.mark2.hrms.payroll.mapper.EmployeeSalaryMapper;
import com.mark2.hrms.payroll.repository.EmployeeSalaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeSalaryService {

    private final EmployeeSalaryRepository repository;
    private final EmployeeSalaryMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeSalaryResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee salaries: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeSalaryResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary: companyId={}, id={}", companyId, id);
        EmployeeSalary entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeSalaryResponse create(EmployeeSalaryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeSalary entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        normalizeDefaults(entity);
        EmployeeSalary saved = repository.save(entity);
        log.info("Created employee salary: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeSalaryResponse update(UUID id, EmployeeSalaryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary: companyId={}, id={}", companyId, id);
        EmployeeSalary entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary not found: " + id));
        mapper.updateEntity(request, entity);
        normalizeDefaults(entity);
        EmployeeSalary saved = repository.save(entity);
        log.info("Updated employee salary: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    private void normalizeDefaults(EmployeeSalary entity) {
        if (entity.getTdsMonthlyOverride() == null) {
            entity.setTdsMonthlyOverride(BigDecimal.ZERO);
        }
        if (entity.getTdsRegime() == null || entity.getTdsRegime().isBlank()) {
            entity.setTdsRegime("NEW");
        }
        if (entity.getPfApplicable() == null) {
            entity.setPfApplicable(Boolean.TRUE);
        }
        if (entity.getEsiApplicable() == null) {
            entity.setEsiApplicable(Boolean.TRUE);
        }
        if (entity.getPtApplicable() == null) {
            entity.setPtApplicable(Boolean.TRUE);
        }
        if (entity.getLwfApplicable() == null) {
            entity.setLwfApplicable(Boolean.TRUE);
        }
        if (entity.getIsCurrent() == null) {
            entity.setIsCurrent(Boolean.TRUE);
        }
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary: companyId={}, id={}", companyId, id);
        EmployeeSalary entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted employee salary: companyId={}, id={}", companyId, id);
    }
}
