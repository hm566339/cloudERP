package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeaveBalanceRequest;
import com.mark2.hrms.leave.dto.response.LeaveBalanceResponse;
import com.mark2.hrms.leave.entity.LeaveBalance;
import com.mark2.hrms.leave.mapper.LeaveBalanceMapper;
import com.mark2.hrms.leave.repository.LeaveBalanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveBalanceService {

    private final LeaveBalanceRepository repository;
    private final LeaveBalanceMapper mapper;

    @Transactional(readOnly = true)
    public Page<LeaveBalanceResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave balances: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeaveBalanceResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave balance: companyId={}, id={}", companyId, id);
        LeaveBalance entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeaveBalanceResponse create(LeaveBalanceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LeaveBalance entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        LeaveBalance saved = repository.save(entity);
        log.info("Created leave balance: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LeaveBalanceResponse update(UUID id, LeaveBalanceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave balance: companyId={}, id={}", companyId, id);
        LeaveBalance entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance not found: " + id));
        mapper.updateEntity(request, entity);
        LeaveBalance saved = repository.save(entity);
        log.info("Updated leave balance: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave balance: companyId={}, id={}", companyId, id);
        LeaveBalance entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance not found: " + id));
        repository.delete(entity);
        log.info("Deleted leave balance: companyId={}, id={}", companyId, id);
    }
}
