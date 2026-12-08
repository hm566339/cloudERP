package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.AttendancePunchRequest;
import com.mark2.hrms.attendance.dto.response.AttendancePunchResponse;
import com.mark2.hrms.attendance.entity.AttendancePunch;
import com.mark2.hrms.attendance.mapper.AttendancePunchMapper;
import com.mark2.hrms.attendance.repository.AttendancePunchRepository;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AttendancePunchService {

    private final AttendancePunchRepository repository;
    private final AttendancePunchMapper mapper;

    @Transactional(readOnly = true)
    public Page<AttendancePunchResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing attendance punches: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AttendancePunchResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance punch: companyId={}, id={}", companyId, id);
        AttendancePunch entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance punch not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public AttendancePunchResponse create(AttendancePunchRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Optional<AttendancePunch> existing = repository.findByCompanyIdAndIdempotencyKey(companyId, request.getIdempotencyKey());
        if (existing.isPresent()) {
            log.debug("Duplicate attendance punch skipped via idempotencyKey: companyId={}, id={}",
                    companyId, existing.get().getId());
            return mapper.toResponse(existing.get());
        }
        AttendancePunch entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        AttendancePunch saved = repository.save(entity);
        log.info("Created attendance punch: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }
}
