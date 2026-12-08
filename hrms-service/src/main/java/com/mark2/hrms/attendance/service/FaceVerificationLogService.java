package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.FaceVerificationLogRequest;
import com.mark2.hrms.attendance.dto.response.FaceVerificationLogResponse;
import com.mark2.hrms.attendance.entity.FaceVerificationLog;
import com.mark2.hrms.attendance.mapper.FaceVerificationLogMapper;
import com.mark2.hrms.attendance.repository.FaceVerificationLogRepository;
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
public class FaceVerificationLogService {

    private final FaceVerificationLogRepository repository;
    private final FaceVerificationLogMapper mapper;

    @Transactional(readOnly = true)
    public Page<FaceVerificationLogResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing face verification logs: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public FaceVerificationLogResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching face verification log: companyId={}, id={}", companyId, id);
        FaceVerificationLog entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Face verification log not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public FaceVerificationLogResponse create(FaceVerificationLogRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceVerificationLog entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        FaceVerificationLog saved = repository.save(entity);
        log.info("Created face verification log: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }
}
