package com.mark2.hrms.employee.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.employee.dto.request.EmployeeProfileRequest;
import com.mark2.hrms.employee.dto.response.EmployeeProfileResponse;
import com.mark2.hrms.employee.entity.EmployeeProfile;
import com.mark2.hrms.employee.mapper.EmployeeProfileMapper;
import com.mark2.hrms.employee.repository.EmployeeProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeProfileService {

    private final EmployeeProfileRepository repository;
    private final EmployeeProfileMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeProfileResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee profiles: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeProfileResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee profile: companyId={}, id={}", companyId, id);
        EmployeeProfile entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeProfileResponse create(EmployeeProfileRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeProfile entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeProfile saved = repository.save(entity);
        log.info("Created employee profile: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeProfileResponse update(UUID id, EmployeeProfileRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee profile: companyId={}, id={}", companyId, id);
        EmployeeProfile entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeProfile saved = repository.save(entity);
        log.info("Updated employee profile: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee profile: companyId={}, id={}", companyId, id);
        EmployeeProfile entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found: " + id));
        repository.delete(entity);
        log.info("Deleted employee profile: companyId={}, id={}", companyId, id);
    }
}
