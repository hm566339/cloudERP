package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.BiometricDeviceLogRequest;
import com.mark2.hrms.attendance.dto.response.BiometricDeviceLogResponse;
import com.mark2.hrms.attendance.entity.BiometricDeviceLog;
import com.mark2.hrms.attendance.mapper.BiometricDeviceLogMapper;
import com.mark2.hrms.attendance.repository.BiometricDeviceLogRepository;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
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
public class BiometricDeviceLogService {

    private final BiometricDeviceLogRepository repository;
    private final BiometricDeviceLogMapper mapper;

    @Transactional(readOnly = true)
    public Page<BiometricDeviceLogResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing biometric device logs: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BiometricDeviceLogResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching biometric device log: companyId={}, id={}", companyId, id);
        BiometricDeviceLog entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric device log not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public BiometricDeviceLogResponse create(BiometricDeviceLogRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (repository.existsByCompanyIdAndIdempotencyKey(companyId, request.getIdempotencyKey())) {
            log.warn("Duplicate biometric device log idempotencyKey rejected: companyId={}, idempotencyKey={}",
                    companyId, request.getIdempotencyKey());
            throw new ConflictException("Duplicate biometric device log idempotencyKey: " + request.getIdempotencyKey());
        }
        BiometricDeviceLog entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        BiometricDeviceLog saved = repository.save(entity);
        log.info("Created biometric device log: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }
}
