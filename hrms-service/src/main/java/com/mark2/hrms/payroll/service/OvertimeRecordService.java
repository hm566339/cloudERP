package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.OvertimeRecordRequest;
import com.mark2.hrms.payroll.dto.response.OvertimeRecordResponse;
import com.mark2.hrms.payroll.entity.OvertimeRecord;
import com.mark2.hrms.payroll.mapper.OvertimeRecordMapper;
import com.mark2.hrms.payroll.repository.OvertimeRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OvertimeRecordService {

    private final OvertimeRecordRepository repository;
    private final OvertimeRecordMapper mapper;

    @Transactional(readOnly = true)
    public Page<OvertimeRecordResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing overtime records: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public OvertimeRecordResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching overtime record: companyId={}, id={}", companyId, id);
        OvertimeRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Overtime record not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public OvertimeRecordResponse create(OvertimeRecordRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        OvertimeRecord entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        OvertimeRecord saved = repository.save(entity);
        log.info("Created overtime record: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public OvertimeRecordResponse update(UUID id, OvertimeRecordRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching overtime record: companyId={}, id={}", companyId, id);
        OvertimeRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Overtime record not found: " + id));
        mapper.updateEntity(request, entity);
        OvertimeRecord saved = repository.save(entity);
        log.info("Updated overtime record: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching overtime record: companyId={}, id={}", companyId, id);
        OvertimeRecord entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Overtime record not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted overtime record: companyId={}, id={}", companyId, id);
    }
}
