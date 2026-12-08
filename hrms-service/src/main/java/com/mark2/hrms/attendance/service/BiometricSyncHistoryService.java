package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.BiometricSyncHistoryRequest;
import com.mark2.hrms.attendance.dto.response.BiometricSyncHistoryResponse;
import com.mark2.hrms.attendance.entity.BiometricSyncHistory;
import com.mark2.hrms.attendance.mapper.BiometricSyncHistoryMapper;
import com.mark2.hrms.attendance.repository.BiometricSyncHistoryRepository;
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
public class BiometricSyncHistoryService {

    private final BiometricSyncHistoryRepository repository;
    private final BiometricSyncHistoryMapper mapper;

    @Transactional(readOnly = true)
    public Page<BiometricSyncHistoryResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing biometric sync history: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BiometricSyncHistoryResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching biometric sync history: companyId={}, id={}", companyId, id);
        BiometricSyncHistory entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric sync history not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public BiometricSyncHistoryResponse create(BiometricSyncHistoryRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        BiometricSyncHistory entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        BiometricSyncHistory saved = repository.save(entity);
        log.info("Created biometric sync history: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }
}
