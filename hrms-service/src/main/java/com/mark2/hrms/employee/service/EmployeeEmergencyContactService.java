package com.mark2.hrms.employee.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.employee.dto.request.EmployeeEmergencyContactRequest;
import com.mark2.hrms.employee.dto.response.EmployeeEmergencyContactResponse;
import com.mark2.hrms.employee.entity.EmployeeEmergencyContact;
import com.mark2.hrms.employee.mapper.EmployeeEmergencyContactMapper;
import com.mark2.hrms.employee.repository.EmployeeEmergencyContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeEmergencyContactService {

    private final EmployeeEmergencyContactRepository repository;
    private final EmployeeEmergencyContactMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeEmergencyContactResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing emergency contacts: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeEmergencyContactResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching emergency contact: companyId={}, id={}", companyId, id);
        EmployeeEmergencyContact entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeEmergencyContactResponse create(EmployeeEmergencyContactRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeEmergencyContact entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeEmergencyContact saved = repository.save(entity);
        log.info("Created emergency contact: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeEmergencyContactResponse update(UUID id, EmployeeEmergencyContactRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching emergency contact: companyId={}, id={}", companyId, id);
        EmployeeEmergencyContact entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeEmergencyContact saved = repository.save(entity);
        log.info("Updated emergency contact: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching emergency contact: companyId={}, id={}", companyId, id);
        EmployeeEmergencyContact entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted emergency contact: companyId={}, id={}", companyId, id);
    }
}
