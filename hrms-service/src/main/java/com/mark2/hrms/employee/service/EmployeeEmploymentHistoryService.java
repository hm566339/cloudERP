package com.mark2.hrms.employee.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.employee.dto.request.EmployeeEmploymentHistoryRequest;
import com.mark2.hrms.employee.dto.response.EmployeeEmploymentHistoryResponse;
import com.mark2.hrms.employee.entity.EmployeeEmploymentHistory;
import com.mark2.hrms.employee.mapper.EmployeeEmploymentHistoryMapper;
import com.mark2.hrms.employee.repository.EmployeeEmploymentHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeEmploymentHistoryService {

    private final EmployeeEmploymentHistoryRepository repository;
    private final EmployeeEmploymentHistoryMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeEmploymentHistoryResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employment history: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeEmploymentHistoryResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employment history: companyId={}, id={}", companyId, id);
        EmployeeEmploymentHistory entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employment history not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeEmploymentHistoryResponse create(EmployeeEmploymentHistoryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeEmploymentHistory entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeEmploymentHistory saved = repository.save(entity);
        log.info("Created employment history: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeEmploymentHistoryResponse update(UUID id, EmployeeEmploymentHistoryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employment history: companyId={}, id={}", companyId, id);
        EmployeeEmploymentHistory entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employment history not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeEmploymentHistory saved = repository.save(entity);
        log.info("Updated employment history: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employment history: companyId={}, id={}", companyId, id);
        EmployeeEmploymentHistory entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employment history not found: " + id));
        repository.delete(entity);
        log.info("Deleted employment history: companyId={}, id={}", companyId, id);
    }
}
