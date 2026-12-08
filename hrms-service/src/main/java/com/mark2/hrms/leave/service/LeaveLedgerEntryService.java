package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeaveLedgerEntryRequest;
import com.mark2.hrms.leave.dto.response.LeaveLedgerEntryResponse;
import com.mark2.hrms.leave.entity.LeaveLedgerEntry;
import com.mark2.hrms.leave.mapper.LeaveLedgerEntryMapper;
import com.mark2.hrms.leave.repository.LeaveLedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveLedgerEntryService {

    private final LeaveLedgerEntryRepository repository;
    private final LeaveLedgerEntryMapper mapper;

    @Transactional(readOnly = true)
    public Page<LeaveLedgerEntryResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave ledger entries: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeaveLedgerEntryResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave ledger entry: companyId={}, id={}", companyId, id);
        LeaveLedgerEntry entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave ledger entry not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeaveLedgerEntryResponse create(LeaveLedgerEntryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (repository.existsByCompanyIdAndIdempotencyKey(companyId, request.getIdempotencyKey())) {
            log.warn("Duplicate leave ledger idempotencyKey rejected: companyId={}, idempotencyKey={}",
                    companyId, request.getIdempotencyKey());
            throw new ConflictException("Duplicate leave ledger idempotencyKey: " + request.getIdempotencyKey());
        }
        LeaveLedgerEntry entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        LeaveLedgerEntry saved = repository.save(entity);
        log.info("Created leave ledger entry: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }
}
