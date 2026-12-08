package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayrollArrearRequest;
import com.mark2.hrms.payroll.dto.response.PayrollArrearResponse;
import com.mark2.hrms.payroll.entity.PayrollArrear;
import com.mark2.hrms.payroll.mapper.PayrollArrearsMapper;
import com.mark2.hrms.payroll.repository.PayrollArrearRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollArrearsService {

    private final PayrollArrearRepository repository;
    private final PayrollArrearsMapper mapper;

    @Transactional(readOnly = true)
    public Page<PayrollArrearResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payroll arrears: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayrollArrearResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll arrear: companyId={}, id={}", companyId, id);
        PayrollArrear entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll arrear not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayrollArrearResponse create(PayrollArrearRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollArrear entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        PayrollArrear saved = repository.save(entity);
        log.info("Created payroll arrear: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayrollArrearResponse update(UUID id, PayrollArrearRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll arrear: companyId={}, id={}", companyId, id);
        PayrollArrear entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll arrear not found: " + id));
        mapper.updateEntity(request, entity);
        PayrollArrear saved = repository.save(entity);
        log.info("Updated payroll arrear: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll arrear: companyId={}, id={}", companyId, id);
        PayrollArrear entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll arrear not found: " + id));
        repository.delete(entity);
        log.info("Deleted payroll arrear: companyId={}, id={}", companyId, id);
    }
}
