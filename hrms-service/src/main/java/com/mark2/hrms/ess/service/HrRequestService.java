package com.mark2.hrms.ess.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.ess.dto.request.HrRequestRequest;
import com.mark2.hrms.ess.dto.response.HrRequestResponse;
import com.mark2.hrms.ess.entity.HrRequest;
import com.mark2.hrms.ess.mapper.HrRequestMapper;
import com.mark2.hrms.ess.repository.HrRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrRequestService {

    private final HrRequestRepository repository;
    private final HrRequestMapper mapper;

    @Transactional(readOnly = true)
    public Page<HrRequestResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing HR requests: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public HrRequestResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR request: companyId={}, id={}", companyId, id);
        HrRequest entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public HrRequestResponse create(HrRequestRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        HrRequest entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        HrRequest saved = repository.save(entity);
        log.info("Created HR request: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public HrRequestResponse update(UUID id, HrRequestRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR request: companyId={}, id={}", companyId, id);
        HrRequest entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found: " + id));
        mapper.updateEntity(request, entity);
        HrRequest saved = repository.save(entity);
        log.info("Updated HR request: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR request: companyId={}, id={}", companyId, id);
        HrRequest entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR request not found: " + id));
        repository.delete(entity);
        log.info("Deleted HR request: companyId={}, id={}", companyId, id);
    }
}
