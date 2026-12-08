package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.EmployeeBiometricMappingRequest;
import com.mark2.hrms.attendance.dto.response.EmployeeBiometricMappingResponse;
import com.mark2.hrms.attendance.entity.EmployeeBiometricMapping;
import com.mark2.hrms.attendance.mapper.EmployeeBiometricMappingMapper;
import com.mark2.hrms.attendance.repository.EmployeeBiometricMappingRepository;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeBiometricMappingService {

    private final EmployeeBiometricMappingRepository repository;
    private final EmployeeBiometricMappingMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeBiometricMappingResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee biometric mappings: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeBiometricMappingResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee biometric mapping: companyId={}, id={}", companyId, id);
        EmployeeBiometricMapping entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee biometric mapping not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeBiometricMappingResponse create(EmployeeBiometricMappingRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeBiometricMapping entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeBiometricMapping saved = repository.save(entity);
        log.info("Created employee biometric mapping: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeBiometricMappingResponse update(UUID id, EmployeeBiometricMappingRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee biometric mapping: companyId={}, id={}", companyId, id);
        EmployeeBiometricMapping entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee biometric mapping not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeBiometricMapping saved = repository.save(entity);
        log.info("Updated employee biometric mapping: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee biometric mapping: companyId={}, id={}", companyId, id);
        EmployeeBiometricMapping entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee biometric mapping not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted employee biometric mapping: companyId={}, id={}", companyId, id);
    }
}
