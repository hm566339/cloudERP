package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.HolidayRequest;
import com.mark2.hrms.leave.dto.response.HolidayResponse;
import com.mark2.hrms.leave.entity.Holiday;
import com.mark2.hrms.leave.mapper.HolidayMapper;
import com.mark2.hrms.leave.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HolidayService {

    private final HolidayRepository repository;
    private final HolidayMapper mapper;

    @Transactional(readOnly = true)
    public Page<HolidayResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing holidays: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public HolidayResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching holiday: companyId={}, id={}", companyId, id);
        Holiday entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public HolidayResponse create(HolidayRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Holiday entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        Holiday saved = repository.save(entity);
        log.info("Created holiday: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public HolidayResponse update(UUID id, HolidayRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching holiday: companyId={}, id={}", companyId, id);
        Holiday entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found: " + id));
        mapper.updateEntity(request, entity);
        Holiday saved = repository.save(entity);
        log.info("Updated holiday: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching holiday: companyId={}, id={}", companyId, id);
        Holiday entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted holiday: companyId={}, id={}", companyId, id);
    }
}
