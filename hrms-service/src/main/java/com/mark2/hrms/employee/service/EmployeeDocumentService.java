package com.mark2.hrms.employee.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.employee.dto.request.EmployeeDocumentRequest;
import com.mark2.hrms.employee.dto.response.EmployeeDocumentResponse;
import com.mark2.hrms.employee.entity.EmployeeDocument;
import com.mark2.hrms.employee.mapper.EmployeeDocumentMapper;
import com.mark2.hrms.employee.repository.EmployeeDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeDocumentService {

    private final EmployeeDocumentRepository repository;
    private final EmployeeDocumentMapper mapper;

    @Transactional(readOnly = true)
    public Page<EmployeeDocumentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee documents: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeDocumentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee document: companyId={}, id={}", companyId, id);
        EmployeeDocument entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee document not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeDocumentResponse create(EmployeeDocumentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        EmployeeDocument entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        EmployeeDocument saved = repository.save(entity);
        log.info("Created employee document: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeDocumentResponse update(UUID id, EmployeeDocumentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee document: companyId={}, id={}", companyId, id);
        EmployeeDocument entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee document not found: " + id));
        mapper.updateEntity(request, entity);
        EmployeeDocument saved = repository.save(entity);
        log.info("Updated employee document: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee document: companyId={}, id={}", companyId, id);
        EmployeeDocument entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee document not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted employee document: companyId={}, id={}", companyId, id);
    }
}
