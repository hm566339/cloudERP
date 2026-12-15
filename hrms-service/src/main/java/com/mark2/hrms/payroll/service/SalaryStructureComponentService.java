package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.SalaryStructureComponentRequest;
import com.mark2.hrms.payroll.dto.response.SalaryStructureComponentResponse;
import com.mark2.hrms.payroll.entity.SalaryStructureComponent;
import com.mark2.hrms.payroll.mapper.SalaryStructureComponentMapper;
import com.mark2.hrms.payroll.repository.SalaryStructureComponentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryStructureComponentService {

    private final SalaryStructureComponentRepository repository;
    private final SalaryStructureComponentMapper mapper;

    @Transactional(readOnly = true)
    public Page<SalaryStructureComponentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing salary structure components: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SalaryStructureComponentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure component: companyId={}, id={}", companyId, id);
        SalaryStructureComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure component not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public SalaryStructureComponentResponse create(SalaryStructureComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        SalaryStructureComponent entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        normalizeDefaults(entity);
        SalaryStructureComponent saved = repository.save(entity);
        log.info("Created salary structure component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalaryStructureComponentResponse update(UUID id, SalaryStructureComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure component: companyId={}, id={}", companyId, id);
        SalaryStructureComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure component not found: " + id));
        mapper.updateEntity(request, entity);
        normalizeDefaults(entity);
        SalaryStructureComponent saved = repository.save(entity);
        log.info("Updated salary structure component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    private void normalizeDefaults(SalaryStructureComponent entity) {
        if (entity.getCalculationMode() == null || entity.getCalculationMode().isBlank()) {
            entity.setCalculationMode("PERCENT_OF_CTC");
        }
        if (entity.getPercentage() == null) {
            entity.setPercentage(BigDecimal.ZERO);
        }
        if (entity.getFixedAmount() == null) {
            entity.setFixedAmount(BigDecimal.ZERO);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(1);
        }
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure component: companyId={}, id={}", companyId, id);
        SalaryStructureComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure component not found: " + id));
        repository.delete(entity);
        log.info("Deleted salary structure component: companyId={}, id={}", companyId, id);
    }
}
