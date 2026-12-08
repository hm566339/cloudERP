package com.mark2.hrms.org.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.ShiftRequest;
import com.mark2.hrms.org.dto.response.ShiftResponse;
import com.mark2.hrms.org.entity.Shift;
import com.mark2.hrms.org.mapper.ShiftMapper;
import com.mark2.hrms.org.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ShiftService {

    private final ShiftRepository repository;
    private final ShiftMapper mapper;

    @Transactional(readOnly = true)
    public Page<ShiftResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing shifts companyId={} page={} size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ShiftResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching shift id={} companyId={}", id, companyId);
        Shift entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public ShiftResponse create(ShiftRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (repository.existsByCompanyIdAndCodeAndIsDeletedFalse(companyId, request.getCode())) {
            log.warn("Duplicate shift code={} companyId={}", request.getCode(), companyId);
            throw new ConflictException("Shift code already exists: " + request.getCode());
        }
        Shift entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        Shift saved = repository.save(entity);
        log.info("Created shift id={} code={} companyId={}", saved.getId(), saved.getCode(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public ShiftResponse update(UUID id, ShiftRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Shift entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift not found: " + id));
        mapper.updateEntity(request, entity);
        Shift saved = repository.save(entity);
        log.info("Updated shift id={} companyId={}", saved.getId(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Shift entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted shift id={} companyId={}", id, companyId);
    }
}
