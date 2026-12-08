package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.BiometricDeviceRequest;
import com.mark2.hrms.attendance.dto.response.BiometricDeviceResponse;
import com.mark2.hrms.attendance.entity.BiometricDevice;
import com.mark2.hrms.attendance.mapper.BiometricDeviceMapper;
import com.mark2.hrms.attendance.repository.BiometricDeviceRepository;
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
public class BiometricDeviceService {

    private final BiometricDeviceRepository repository;
    private final BiometricDeviceMapper mapper;
    private final HrmsCryptoService cryptoService;

    @Transactional(readOnly = true)
    public Page<BiometricDeviceResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public BiometricDeviceResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        BiometricDevice entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric device not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public BiometricDeviceResponse create(BiometricDeviceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        BiometricDevice entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        if (StringUtils.hasText(request.getApiKey())) {
            entity.setApiKeyEncrypted(cryptoService.encrypt(request.getApiKey()));
        }
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public BiometricDeviceResponse update(UUID id, BiometricDeviceRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        BiometricDevice entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric device not found: " + id));
        mapper.updateEntity(request, entity);
        if (StringUtils.hasText(request.getApiKey())) {
            entity.setApiKeyEncrypted(cryptoService.encrypt(request.getApiKey()));
        }
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        BiometricDevice entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric device not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
    }
}
