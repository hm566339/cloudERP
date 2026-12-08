package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayrollRunRequest;
import com.mark2.hrms.payroll.dto.response.PayrollRunResponse;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollRunMapper;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollRunService {

    private final PayrollRunRepository repository;
    private final PayrollRunMapper mapper;

    @Transactional(readOnly = true)
    public Page<PayrollRunResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payroll runs: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayrollRunResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll run: companyId={}, id={}", companyId, id);
        PayrollRun entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayrollRunResponse create(PayrollRunRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollRun entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        PayrollRun saved = repository.save(entity);
        log.info("Created payroll run: companyId={}, id={}, status={}", companyId, saved.getId(), saved.getStatus());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayrollRunResponse update(UUID id, PayrollRunRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll run: companyId={}, id={}", companyId, id);
        PayrollRun entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        assertMutable(entity);
        mapper.updateEntity(request, entity);
        PayrollRun saved = repository.save(entity);
        log.info("Updated payroll run: companyId={}, id={}, status={}", companyId, saved.getId(), saved.getStatus());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll run: companyId={}, id={}", companyId, id);
        PayrollRun entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        assertMutable(entity);
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted payroll run: companyId={}, id={}", companyId, id);
    }

    private void assertMutable(PayrollRun entity) {
        if (entity.getStatus() == PayrollRunStatus.APPROVED || entity.getStatus() == PayrollRunStatus.PAID) {
            log.warn("Rejected mutation of finalized payroll run: companyId={}, id={}, status={}",
                    entity.getCompanyId(), entity.getId(), entity.getStatus());
            throw new BusinessRuleException("Cannot modify or delete a finalized payroll run in status: " + entity.getStatus());
        }
    }
}
