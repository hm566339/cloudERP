package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.FaceRecognitionCameraRequest;
import com.mark2.hrms.attendance.dto.response.FaceRecognitionCameraResponse;
import com.mark2.hrms.attendance.entity.FaceRecognitionCamera;
import com.mark2.hrms.attendance.mapper.FaceRecognitionCameraMapper;
import com.mark2.hrms.attendance.repository.FaceRecognitionCameraRepository;
import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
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
    private final CodeGeneratorService codeGenerator;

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
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCameraCode(), request.getAutoGenerateCode());
        FaceRecognitionCamera saved = codeGenerator.executeWithSavepointRetry(isAuto, "Face camera", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.FACE_CAMERA, request.getCameraCode(), request.getAutoGenerateCode(), null);
            FaceRecognitionCamera entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCameraCode(resolvedCode);
            if (StringUtils.hasText(request.getDeviceSecret())) {
                entity.setDeviceSecretEncrypted(cryptoService.encrypt(request.getDeviceSecret()));
            }
            return repository.saveAndFlush(entity);
        });
        return mapper.toResponse(saved);
    }

    @Transactional
    public FaceRecognitionCameraResponse update(UUID id, FaceRecognitionCameraRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        FaceRecognitionCamera entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Face recognition camera not found: " + id));
        String immutableCode = entity.getCameraCode();
        mapper.updateEntity(request, entity);
        entity.setCameraCode(immutableCode);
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
