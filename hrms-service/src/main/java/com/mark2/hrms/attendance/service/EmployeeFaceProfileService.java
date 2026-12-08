package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.EmployeeFaceProfileRequest;
import com.mark2.hrms.attendance.dto.response.EmployeeFaceProfileResponse;
import com.mark2.hrms.attendance.entity.EmployeeFaceProfile;
import com.mark2.hrms.attendance.mapper.EmployeeFaceProfileMapper;
import com.mark2.hrms.attendance.repository.EmployeeFaceProfileRepository;
import com.mark2.hrms.common.security.HrmsCryptoService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeFaceProfileService {

    private final EmployeeFaceProfileRepository repository;
    private final EmployeeFaceProfileMapper mapper;
    private final HrmsCryptoService cryptoService;

    @Transactional(readOnly = true)
    public Page<EmployeeFaceProfileResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing employee face profiles: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeFaceProfileResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee face profile: companyId={}, id={}", companyId, id);
        EmployeeFaceProfile entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee face profile not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public EmployeeFaceProfileResponse enroll(EmployeeFaceProfileRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (!Boolean.TRUE.equals(request.getConsentGiven())) {
            log.warn("Face profile enrollment rejected due to missing consent: companyId={}, employeeId={}",
                    companyId, request.getEmployeeId());
            throw new BusinessRuleException("Explicit biometric consent is required to enroll a face profile");
        }
        String serialized = request.getEmbedding().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));

        EmployeeFaceProfile entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        entity.setEmbeddingEncrypted(cryptoService.encrypt(serialized));
        entity.setTemplateHash(sha256Hex(serialized));
        entity.setConsentTimestamp(OffsetDateTime.now());
        entity.setConsentWithdrawnAt(null);
        entity.setIsActive(true);
        EmployeeFaceProfile saved = repository.save(entity);
        log.info("Enrolled employee face profile: companyId={}, id={}, employeeId={}",
                companyId, saved.getId(), saved.getEmployeeId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public EmployeeFaceProfileResponse withdrawConsent(UUID id, String reason) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee face profile: companyId={}, id={}", companyId, id);
        EmployeeFaceProfile entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee face profile not found: " + id));
        entity.setConsentGiven(false);
        entity.setConsentWithdrawnAt(OffsetDateTime.now());
        entity.setRevocationReason(reason);
        entity.setIsActive(false);
        EmployeeFaceProfile saved = repository.save(entity);
        log.info("Withdrew biometric consent for face profile: companyId={}, id={}", companyId, id);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching employee face profile: companyId={}, id={}", companyId, id);
        EmployeeFaceProfile entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee face profile not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted employee face profile: companyId={}, id={}", companyId, id);
    }

    private String sha256Hex(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash face template", e);
        }
    }
}
