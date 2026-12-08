package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.PostingType;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayrollAccountingPostingRequest;
import com.mark2.hrms.payroll.dto.response.PayrollAccountingPostingResponse;
import com.mark2.hrms.payroll.entity.PayrollAccountingPosting;
import com.mark2.hrms.payroll.mapper.PayrollAccountingPostingMapper;
import com.mark2.hrms.payroll.repository.PayrollAccountingPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollAccountingPostingService {

    private final PayrollAccountingPostingRepository repository;
    private final PayrollAccountingPostingMapper mapper;

    @Transactional(readOnly = true)
    public Page<PayrollAccountingPostingResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payroll accounting postings: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayrollAccountingPostingResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll accounting posting: companyId={}, id={}", companyId, id);
        PayrollAccountingPosting entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accounting posting not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayrollAccountingPostingResponse create(PayrollAccountingPostingRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (request.getTotalDebit().compareTo(request.getTotalCredit()) != 0
                || request.getTotalDebit().compareTo(java.math.BigDecimal.ZERO) < 0) {
            log.warn("Rejected unbalanced payroll accounting posting: companyId={}, totalDebit={}, totalCredit={}",
                    companyId, request.getTotalDebit(), request.getTotalCredit());
            throw new BusinessRuleException("Accounting posting must be balanced (totalDebit == totalCredit >= 0)");
        }
        if (request.getPostingType() == PostingType.REVERSAL && request.getReversalOfPostingId() != null
                && repository.existsByCompanyIdAndReversalOfPostingIdAndPostingType(
                        companyId, request.getReversalOfPostingId(), PostingType.REVERSAL)) {
            log.warn("Rejected duplicate reversal posting: companyId={}, reversalOfPostingId={}",
                    companyId, request.getReversalOfPostingId());
            throw new ConflictException("Reversal already exists for posting: " + request.getReversalOfPostingId());
        }
        if (repository.existsByCompanyIdAndIdempotencyKey(companyId, request.getIdempotencyKey())) {
            log.warn("Rejected duplicate accounting posting idempotencyKey: companyId={}, idempotencyKey={}",
                    companyId, request.getIdempotencyKey());
            throw new ConflictException("Duplicate accounting posting idempotencyKey: " + request.getIdempotencyKey());
        }
        PayrollAccountingPosting entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        PayrollAccountingPosting saved = repository.save(entity);
        log.info("Created payroll accounting posting: companyId={}, id={}, postingType={}",
                companyId, saved.getId(), saved.getPostingType());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayrollAccountingPostingResponse update(UUID id, PayrollAccountingPostingRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll accounting posting: companyId={}, id={}", companyId, id);
        PayrollAccountingPosting entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accounting posting not found: " + id));
        mapper.updateEntity(request, entity);
        PayrollAccountingPosting saved = repository.save(entity);
        log.info("Updated payroll accounting posting: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll accounting posting: companyId={}, id={}", companyId, id);
        PayrollAccountingPosting entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accounting posting not found: " + id));
        repository.delete(entity);
        log.info("Deleted payroll accounting posting: companyId={}, id={}", companyId, id);
    }
}
