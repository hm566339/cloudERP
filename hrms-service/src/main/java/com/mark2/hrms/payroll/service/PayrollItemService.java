package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayrollItemRequest;
import com.mark2.hrms.payroll.dto.response.PayrollItemResponse;
import com.mark2.hrms.payroll.entity.PayrollItem;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollItemMapper;
import com.mark2.hrms.payroll.repository.PayrollItemRepository;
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
public class PayrollItemService {

    private final PayrollItemRepository repository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayrollItemMapper mapper;

    @Transactional(readOnly = true)
    public Page<PayrollItemResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payroll items: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayrollItemResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item: companyId={}, id={}", companyId, id);
        PayrollItem entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayrollItemResponse create(PayrollItemRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollRun run = payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(request.getPayrollRunId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + request.getPayrollRunId()));
        if (run.getStatus() == PayrollRunStatus.APPROVED || run.getStatus() == PayrollRunStatus.PAID) {
            log.warn("Rejected payroll item creation on finalized run: companyId={}, payrollRunId={}, status={}",
                    companyId, run.getId(), run.getStatus());
            throw new BusinessRuleException("Cannot add items to a finalized payroll run");
        }
        PayrollItem entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        PayrollItem saved = repository.save(entity);
        log.info("Created payroll item: companyId={}, id={}, payrollRunId={}", companyId, saved.getId(), run.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayrollItemResponse update(UUID id, PayrollItemRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item: companyId={}, id={}", companyId, id);
        PayrollItem entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + id));
        assertMutable(entity, companyId);
        mapper.updateEntity(request, entity);
        PayrollItem saved = repository.save(entity);
        log.info("Updated payroll item: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item: companyId={}, id={}", companyId, id);
        PayrollItem entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + id));
        assertMutable(entity, companyId);
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted payroll item: companyId={}, id={}", companyId, id);
    }

    private void assertMutable(PayrollItem entity, UUID companyId) {
        if (entity.getFinalizedAt() != null) {
            log.warn("Rejected mutation of finalized payroll item: companyId={}, id={}", companyId, entity.getId());
            throw new BusinessRuleException("Cannot modify or delete a finalized payroll item");
        }
        payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(entity.getPayrollRunId(), companyId)
                .ifPresent(run -> {
                    if (run.getStatus() == PayrollRunStatus.APPROVED || run.getStatus() == PayrollRunStatus.PAID) {
                        log.warn("Rejected payroll item mutation on finalized run: companyId={}, itemId={}, runId={}, status={}",
                                companyId, entity.getId(), run.getId(), run.getStatus());
                        throw new BusinessRuleException("Cannot modify or delete item of a finalized payroll run");
                    }
                });
    }
}
