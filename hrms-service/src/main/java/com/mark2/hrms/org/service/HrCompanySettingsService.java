package com.mark2.hrms.org.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.org.dto.request.HrCompanySettingsRequest;
import com.mark2.hrms.org.dto.response.HrCompanySettingsResponse;
import com.mark2.hrms.org.entity.HrCompanySettings;
import com.mark2.hrms.org.mapper.HrCompanySettingsMapper;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import com.mark2.hrms.org.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrCompanySettingsService {

    private final HrCompanySettingsRepository repository;
    private final ShiftRepository shiftRepository;
    private final HrCompanySettingsMapper mapper;

    @Transactional(readOnly = true)
    public HrCompanySettingsResponse getCurrent() {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR company settings companyId={}", companyId);
        return repository.findByCompanyId(companyId)
                .map(mapper::toResponse)
                .orElseGet(() -> HrCompanySettingsResponse.builder()
                        .companyId(companyId)
                        .employeeIdPrefix("EMP-")
                        .employeeIdSeq(1)
                        .workingDaysPerMonth(26)
                        .payrollCutoffDay(25)
                        .faceRecognitionThreshold(new BigDecimal("0.85"))
                        .livenessRequired(true)
                        .duplicatePunchWindowMinutes(5)
                        .geofencingEnabled(false)
                        .defaultGeofenceRadiusMeters(150)
                        .build());
    }

    @Transactional
    public HrCompanySettingsResponse upsert(HrCompanySettingsRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        if (request.getDefaultShiftId() != null) {
            shiftRepository.findByIdAndCompanyIdAndIsDeletedFalse(request.getDefaultShiftId(), companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Default shift not found: " + request.getDefaultShiftId()));
        }
        HrCompanySettings entity = repository.findByCompanyId(companyId)
                .map(existing -> {
                    mapper.updateEntity(request, existing);
                    return existing;
                })
                .orElseGet(() -> {
                    HrCompanySettings created = mapper.toEntity(request);
                    created.setCompanyId(companyId);
                    return created;
                });
        HrCompanySettings saved = repository.save(entity);
        log.info("Saved HR company settings id={} companyId={}", saved.getId(), companyId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public HrCompanySettingsResponse assignPrimaryShift(UUID shiftId) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        shiftRepository.findByIdAndCompanyIdAndIsDeletedFalse(shiftId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift not found: " + shiftId));
        HrCompanySettings entity = repository.findByCompanyId(companyId)
                .orElseGet(() -> {
                    HrCompanySettings created = new HrCompanySettings();
                    created.setCompanyId(companyId);
                    return created;
                });
        entity.setDefaultShiftId(shiftId);
        HrCompanySettings saved = repository.save(entity);
        log.info("Assigned primary shiftId={} to companyId={}", shiftId, companyId);
        return mapper.toResponse(saved);
    }
}
