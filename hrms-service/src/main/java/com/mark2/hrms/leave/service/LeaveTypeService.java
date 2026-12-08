package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeaveTypeRequest;
import com.mark2.hrms.leave.dto.response.LeaveTypeResponse;
import com.mark2.hrms.leave.entity.LeaveType;
import com.mark2.hrms.leave.mapper.LeaveTypeMapper;
import com.mark2.hrms.leave.repository.LeaveTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveTypeService {

    private final LeaveTypeRepository repository;
    private final LeaveTypeMapper mapper;

    @Transactional(readOnly = true)
    public Page<LeaveTypeResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave types: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeaveTypeResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeaveTypeResponse create(LeaveTypeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LeaveType entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        LeaveType saved = repository.save(entity);
        log.info("Created leave type: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LeaveTypeResponse update(UUID id, LeaveTypeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        mapper.updateEntity(request, entity);
        LeaveType saved = repository.save(entity);
        log.info("Updated leave type: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted leave type: companyId={}, id={}", companyId, id);
    }
}
