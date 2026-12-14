package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.audit.HrmsAuditLogWriter;
import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.config.security.CurrentUserContext;
import com.mark2.hrms.payroll.dto.request.PayrollRunRequest;
import com.mark2.hrms.payroll.dto.response.PayrollRunResponse;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollRunMapper;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollRunService {

    private final PayrollRunRepository repository;
    private final PayrollRunMapper mapper;

    @Autowired(required = false)
    private HrmsAuditLogWriter auditLogWriter;

    @Autowired(required = false)
    private ObjectMapper objectMapper;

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
        PayrollRunResponse response = mapper.toResponse(saved);
        recordAudit(companyId, saved.getId(), "CREATE", null, response);
        return response;
    }

    @Transactional
    public PayrollRunResponse update(UUID id, PayrollRunRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll run: companyId={}, id={}", companyId, id);
        PayrollRun entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        assertMutable(entity);
        PayrollRunResponse before = mapper.toResponse(entity);
        mapper.updateEntity(request, entity);
        PayrollRun saved = repository.save(entity);
        log.info("Updated payroll run: companyId={}, id={}, status={}", companyId, saved.getId(), saved.getStatus());
        PayrollRunResponse after = mapper.toResponse(saved);
        recordAudit(companyId, saved.getId(), "UPDATE", before, after);
        return after;
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll run: companyId={}, id={}", companyId, id);
        PayrollRun entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found: " + id));
        assertMutable(entity);
        PayrollRunResponse before = mapper.toResponse(entity);
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted payroll run: companyId={}, id={}", companyId, id);
        recordAudit(companyId, id, "DELETE", before, null);
    }

    private void recordAudit(UUID companyId, UUID entityId, String action, Object oldVal, Object newVal) {
        if (auditLogWriter == null) return;
        JsonNode oldNode = oldVal != null && objectMapper != null ? objectMapper.valueToTree(oldVal) : null;
        JsonNode newNode = newVal != null && objectMapper != null ? objectMapper.valueToTree(newVal) : null;
        auditLogWriter.record(companyId, CurrentUserContext.getUserId(), "PAYROLL",
                "payroll_runs", entityId, action, oldNode, newNode, null);
    }

    private void assertMutable(PayrollRun entity) {
        if (entity.getStatus() == PayrollRunStatus.APPROVED || entity.getStatus() == PayrollRunStatus.PAID) {
            log.warn("Rejected mutation of finalized payroll run: companyId={}, id={}, status={}",
                    entity.getCompanyId(), entity.getId(), entity.getStatus());
            throw new BusinessRuleException("Cannot modify or delete a finalized payroll run in status: " + entity.getStatus());
        }
    }
}
