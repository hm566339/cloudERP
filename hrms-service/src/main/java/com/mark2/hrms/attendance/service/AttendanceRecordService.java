package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.AttendanceRecordRequest;
import com.mark2.hrms.attendance.dto.response.AttendanceRecordResponse;
import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.attendance.mapper.AttendanceRecordMapper;
import com.mark2.hrms.attendance.repository.AttendanceRecordRepository;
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
public class AttendanceRecordService {

    private final AttendanceRecordRepository repository;
    private final AttendanceRecordMapper mapper;
    private final AttendanceEnrichmentHelper enrichmentHelper;

    @Transactional(readOnly = true)
    public Page<AttendanceRecordResponse> list(int page, int size) {
        return list(page, size, null);
    }

    @Transactional(readOnly = true)
    public Page<AttendanceRecordResponse> list(int page, int size, String search) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing attendance records: companyId={}, page={}, size={}, search={}", companyId, page, size, search);
        Page<AttendanceRecord> entityPage = (search != null && !search.isBlank())
                ? repository.searchByCompanyId(companyId, search.trim(), PaginationMeta.toPageable(page, size))
                : repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size));
        Page<AttendanceRecordResponse> responsePage = entityPage.map(mapper::toResponse);
        enrichmentHelper.enrichRecords(companyId, responsePage.getContent());
        return responsePage;
    }

    @Transactional(readOnly = true)
    public AttendanceRecordResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance record: companyId={}, id={}", companyId, id);
        AttendanceRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found: " + id));
        return enrichmentHelper.enrichRecord(companyId, mapper.toResponse(entity));
    }

    @Transactional
    public AttendanceRecordResponse create(AttendanceRecordRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        AttendanceRecord entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        AttendanceRecord saved = repository.save(entity);
        log.info("Created attendance record: companyId={}, id={}", companyId, saved.getId());
        return enrichmentHelper.enrichRecord(companyId, mapper.toResponse(saved));
    }

    @Transactional
    public AttendanceRecordResponse update(UUID id, AttendanceRecordRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance record: companyId={}, id={}", companyId, id);
        AttendanceRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found: " + id));
        mapper.updateEntity(request, entity);
        AttendanceRecord saved = repository.save(entity);
        log.info("Updated attendance record: companyId={}, id={}", companyId, saved.getId());
        return enrichmentHelper.enrichRecord(companyId, mapper.toResponse(saved));
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching attendance record: companyId={}, id={}", companyId, id);
        AttendanceRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted attendance record: companyId={}, id={}", companyId, id);
    }
}
