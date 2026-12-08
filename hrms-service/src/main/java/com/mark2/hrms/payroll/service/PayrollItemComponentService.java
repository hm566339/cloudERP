package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayrollItemComponentRequest;
import com.mark2.hrms.payroll.dto.response.PayrollItemComponentResponse;
import com.mark2.hrms.payroll.entity.PayrollItemComponent;
import com.mark2.hrms.payroll.mapper.PayrollItemComponentMapper;
import com.mark2.hrms.payroll.repository.PayrollItemComponentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayrollItemComponentService {

    private final PayrollItemComponentRepository repository;
    private final PayrollItemComponentMapper mapper;

    @Transactional(readOnly = true)
    public Page<PayrollItemComponentResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payroll item components: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayrollItemComponentResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item component: companyId={}, id={}", companyId, id);
        PayrollItemComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item component not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayrollItemComponentResponse create(PayrollItemComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        PayrollItemComponent entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        PayrollItemComponent saved = repository.save(entity);
        log.info("Created payroll item component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayrollItemComponentResponse update(UUID id, PayrollItemComponentRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item component: companyId={}, id={}", companyId, id);
        PayrollItemComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item component not found: " + id));
        mapper.updateEntity(request, entity);
        PayrollItemComponent saved = repository.save(entity);
        log.info("Updated payroll item component: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payroll item component: companyId={}, id={}", companyId, id);
        PayrollItemComponent entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item component not found: " + id));
        repository.delete(entity);
        log.info("Deleted payroll item component: companyId={}, id={}", companyId, id);
    }
}
