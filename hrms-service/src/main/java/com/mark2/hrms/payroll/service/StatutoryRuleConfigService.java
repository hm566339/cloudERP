package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.StatutoryRuleConfigRequest;
import com.mark2.hrms.payroll.dto.response.StatutoryRuleConfigResponse;
import com.mark2.hrms.payroll.entity.StatutoryRuleConfig;
import com.mark2.hrms.payroll.mapper.StatutoryRuleConfigMapper;
import com.mark2.hrms.payroll.repository.StatutoryRuleConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StatutoryRuleConfigService {

    private final StatutoryRuleConfigRepository repository;
    private final StatutoryRuleConfigMapper mapper;

    @Transactional(readOnly = true)
    public Page<StatutoryRuleConfigResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing statutory rule configs: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public StatutoryRuleConfigResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching statutory rule config: companyId={}, id={}", companyId, id);
        StatutoryRuleConfig entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Statutory rule config not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public StatutoryRuleConfigResponse create(StatutoryRuleConfigRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        StatutoryRuleConfig entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        StatutoryRuleConfig saved = repository.save(entity);
        log.info("Created statutory rule config: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public StatutoryRuleConfigResponse update(UUID id, StatutoryRuleConfigRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching statutory rule config: companyId={}, id={}", companyId, id);
        StatutoryRuleConfig entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Statutory rule config not found: " + id));
        mapper.updateEntity(request, entity);
        StatutoryRuleConfig saved = repository.save(entity);
        log.info("Updated statutory rule config: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching statutory rule config: companyId={}, id={}", companyId, id);
        StatutoryRuleConfig entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Statutory rule config not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted statutory rule config: companyId={}, id={}", companyId, id);
    }
}
