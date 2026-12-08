package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.EmployeeSalaryComponentRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeSalaryComponentResponse;
import com.mark2.hrms.payroll.entity.EmployeeSalaryComponent;
import com.mark2.hrms.payroll.mapper.EmployeeSalaryComponentMapper;
import com.mark2.hrms.payroll.repository.EmployeeSalaryComponentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeSalaryComponentService {

    private final EmployeeSalaryComponentRepository repository;
    private final EmployeeSalaryComponentMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeSalaryComponentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee salary components: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeSalaryComponentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary component: companyId={}, id={}", companyId, id);
        EmployeeSalaryComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary component not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeSalaryComponentResponse create(EmployeeSalaryComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeSalaryComponent entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeSalaryComponent saved = repository.save(entity);
        log.info("Created employee salary component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeSalaryComponentResponse update(UUID id, EmployeeSalaryComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary component: companyId={}, id={}", companyId, id);
        EmployeeSalaryComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary component not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeSalaryComponent saved = repository.save(entity);
        log.info("Updated employee salary component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee salary component: companyId={}, id={}", companyId, id);
        EmployeeSalaryComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee salary component not found: " + id));
        repository.delete(entity);
        log.info("Deleted employee salary component: companyId={}, id={}", companyId, id);
    }
}
