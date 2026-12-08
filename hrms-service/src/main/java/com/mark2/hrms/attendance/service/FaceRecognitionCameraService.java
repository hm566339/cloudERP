package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.FaceRecognitionCameraRequest;
import com.mark2.hrms.attendance.dto.response.FaceRecognitionCameraResponse;
import com.mark2.hrms.attendance.entity.FaceRecognitionCamera;
import com.mark2.hrms.attendance.mapper.FaceRecognitionCameraMapper;
import com.mark2.hrms.attendance.repository.FaceRecognitionCameraRepository;
import com.mark2.hrms.common.security.HrmsCryptoService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FaceRecognitionCameraService {

    private final FaceRecognitionCameraRepository repository;
    private final FaceRecognitionCameraMapper mapper;
    private final HrmsCryptoService cryptoService;

    @Transactional(readOnly = true)
    public Page<FaceRecognitionCameraResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public FaceRecognitionCameraResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceRecognitionCamera entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Face recognition camera not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public FaceRecognitionCameraResponse create(FaceRecognitionCameraRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceRecognitionCamera entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        if (StringUtils.hasText(request.getDeviceSecret())) {
            entity.setDeviceSecretEncrypted(cryptoService.encrypt(request.getDeviceSecret()));
        }
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public FaceRecognitionCameraResponse update(UUID id, FaceRecognitionCameraRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceRecognitionCamera entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Face recognition camera not found: " + id));
        mapper.updateEntity(request, entity);
        if (StringUtils.hasText(request.getDeviceSecret())) {
            entity.setDeviceSecretEncrypted(cryptoService.encrypt(request.getDeviceSecret()));
        }
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceRecognitionCamera entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Face recognition camera not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
    }
}
