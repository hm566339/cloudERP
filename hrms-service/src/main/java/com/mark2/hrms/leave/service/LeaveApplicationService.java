package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeaveApplicationRequest;
import com.mark2.hrms.leave.dto.response.LeaveApplicationResponse;
import com.mark2.hrms.leave.entity.LeaveApplication;
import com.mark2.hrms.leave.mapper.LeaveApplicationMapper;
import com.mark2.hrms.leave.repository.LeaveApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveApplicationService {

    private final LeaveApplicationRepository repository;
    private final LeaveApplicationMapper mapper;

    @Transactional(readOnly = true)
    public Page<LeaveApplicationResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave applications: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeaveApplicationResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave application: companyId={}, id={}", companyId, id);
        LeaveApplication entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeaveApplicationResponse create(LeaveApplicationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LeaveApplication entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        LeaveApplication saved = repository.save(entity);
        log.info("Created leave application: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LeaveApplicationResponse update(UUID id, LeaveApplicationRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave application: companyId={}, id={}", companyId, id);
        LeaveApplication entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + id));
        mapper.updateEntity(request, entity);
        LeaveApplication saved = repository.save(entity);
        log.info("Updated leave application: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave application: companyId={}, id={}", companyId, id);
        LeaveApplication entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted leave application: companyId={}, id={}", companyId, id);
    }
}
