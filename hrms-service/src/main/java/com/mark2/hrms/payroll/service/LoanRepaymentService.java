package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.LoanRepaymentRequest;
import com.mark2.hrms.payroll.dto.response.LoanRepaymentResponse;
import com.mark2.hrms.payroll.entity.LoanRepayment;
import com.mark2.hrms.payroll.mapper.LoanRepaymentMapper;
import com.mark2.hrms.payroll.repository.LoanRepaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanRepaymentService {

    private final LoanRepaymentRepository repository;
    private final LoanRepaymentMapper mapper;

    @Transactional(readOnly = true)
    public Page<LoanRepaymentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing loan repayments: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LoanRepaymentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching loan repayment: companyId={}, id={}", companyId, id);
        LoanRepayment entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan repayment not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LoanRepaymentResponse create(LoanRepaymentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        LoanRepayment entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        LoanRepayment saved = repository.save(entity);
        log.info("Created loan repayment: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LoanRepaymentResponse update(UUID id, LoanRepaymentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching loan repayment: companyId={}, id={}", companyId, id);
        LoanRepayment entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan repayment not found: " + id));
        mapper.updateEntity(request, entity);
        LoanRepayment saved = repository.save(entity);
        log.info("Updated loan repayment: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching loan repayment: companyId={}, id={}", companyId, id);
        LoanRepayment entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan repayment not found: " + id));
        repository.delete(entity);
        log.info("Deleted loan repayment: companyId={}, id={}", companyId, id);
    }
}
