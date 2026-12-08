package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.FnfSettlementRequest;
import com.mark2.hrms.payroll.dto.response.FnfSettlementResponse;
import com.mark2.hrms.payroll.entity.FnfSettlement;
import com.mark2.hrms.payroll.mapper.FnfSettlementMapper;
import com.mark2.hrms.payroll.repository.FnfSettlementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FnfSettlementService {

    private final FnfSettlementRepository repository;
    private final FnfSettlementMapper mapper;

    @Transactional(readOnly = true)
    public Page<FnfSettlementResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing F&F settlements: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public FnfSettlementResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching F&F settlement: companyId={}, id={}", companyId, id);
        FnfSettlement entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("F&F settlement not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public FnfSettlementResponse create(FnfSettlementRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FnfSettlement entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        FnfSettlement saved = repository.save(entity);
        log.info("Created F&F settlement: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public FnfSettlementResponse update(UUID id, FnfSettlementRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching F&F settlement: companyId={}, id={}", companyId, id);
        FnfSettlement entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("F&F settlement not found: " + id));
        mapper.updateEntity(request, entity);
        FnfSettlement saved = repository.save(entity);
        log.info("Updated F&F settlement: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching F&F settlement: companyId={}, id={}", companyId, id);
        FnfSettlement entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("F&F settlement not found: " + id));
        repository.delete(entity);
        log.info("Deleted F&F settlement: companyId={}, id={}", companyId, id);
    }
}
