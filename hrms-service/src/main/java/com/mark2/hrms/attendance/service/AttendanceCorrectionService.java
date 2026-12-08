package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.AttendanceCorrectionRequest;
import com.mark2.hrms.attendance.dto.response.AttendanceCorrectionResponse;
import com.mark2.hrms.attendance.entity.AttendanceCorrection;
import com.mark2.hrms.attendance.mapper.AttendanceCorrectionMapper;
import com.mark2.hrms.attendance.repository.AttendanceCorrectionRepository;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AttendanceCorrectionService {

    private final AttendanceCorrectionRepository repository;
    private final AttendanceCorrectionMapper mapper;

    @Transactional(readOnly = true)
    public Page<AttendanceCorrectionResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing attendance corrections: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AttendanceCorrectionResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance correction: companyId={}, id={}", companyId, id);
        AttendanceCorrection entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance correction not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public AttendanceCorrectionResponse create(AttendanceCorrectionRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        AttendanceCorrection entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        AttendanceCorrection saved = repository.save(entity);
        log.info("Created attendance correction: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public AttendanceCorrectionResponse update(UUID id, AttendanceCorrectionRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance correction: companyId={}, id={}", companyId, id);
        AttendanceCorrection entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance correction not found: " + id));
        mapper.updateEntity(request, entity);
        AttendanceCorrection saved = repository.save(entity);
        log.info("Updated attendance correction: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance correction: companyId={}, id={}", companyId, id);
        AttendanceCorrection entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance correction not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted attendance correction: companyId={}, id={}", companyId, id);
    }
}
