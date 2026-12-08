package com.mark2.hrms.attendance.controller;

import com.mark2.hrms.attendance.dto.request.BiometricWebhookPushRequest;
import com.mark2.hrms.attendance.dto.response.BiometricWebhookPushResponse;
import com.mark2.hrms.attendance.entity.AttendancePunch;
import com.mark2.hrms.attendance.entity.BiometricDevice;
import com.mark2.hrms.attendance.entity.BiometricDeviceLog;
import com.mark2.hrms.attendance.entity.EmployeeBiometricMapping;
import com.mark2.hrms.attendance.repository.AttendancePunchRepository;
import com.mark2.hrms.attendance.repository.BiometricDeviceLogRepository;
import com.mark2.hrms.attendance.repository.BiometricDeviceRepository;
import com.mark2.hrms.attendance.repository.EmployeeBiometricMappingRepository;
import com.mark2.hrms.attendance.service.AttendanceRollupService;
import com.mark2.hrms.common.enums.DeviceStatus;
import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.common.enums.PunchType;
import com.mark2.hrms.common.security.HrmsCryptoService;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/hr/biometric/webhook")
@RequiredArgsConstructor
@Slf4j
public class BiometricWebhookController {

    private final BiometricDeviceRepository deviceRepository;
    private final EmployeeBiometricMappingRepository mappingRepository;
    private final BiometricDeviceLogRepository deviceLogRepository;
    private final AttendancePunchRepository punchRepository;
    private final AttendanceRollupService attendanceRollupService;
    private final HrmsCryptoService cryptoService;
    private final ObjectMapper objectMapper;

    @PostMapping("/push")
    @Transactional
    public ResponseEntity<ApiResponse<BiometricWebhookPushResponse>> push(
            @RequestHeader(value = "X-Device-Api-Key", required = false) String deviceApiKey,
            @RequestHeader(value = "X-Company-Id", required = false) UUID headerCompanyId,
            @RequestBody BiometricWebhookPushRequest request) {

        BiometricDevice device = resolveDevice(request, headerCompanyId);
        if (!Boolean.TRUE.equals(device.getIsActive())) {
            throw new BusinessRuleException("Biometric device is inactive: " + device.getDeviceCode());
        }
        if (StringUtils.hasText(device.getApiKeyEncrypted())) {
            String expectedKey = cryptoService.decrypt(device.getApiKeyEncrypted());
            if (!StringUtils.hasText(deviceApiKey) || !expectedKey.equals(deviceApiKey)) {
                throw new BusinessRuleException("Invalid biometric device API key");
            }
        }

        UUID companyId = device.getCompanyId();
        List<BiometricWebhookPushRequest.PunchItem> items = extractItems(request);

        int processed = 0;
        int duplicates = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();
        Set<Map.Entry<UUID, LocalDate>> rollupTargets = new LinkedHashSet<>();

        for (BiometricWebhookPushRequest.PunchItem item : items) {
            String idemKey = StringUtils.hasText(item.getIdempotencyKey())
                    ? item.getIdempotencyKey()
                    : device.getDeviceCode() + ":" + item.getBiometricUserId() + ":" + item.getPunchTime().toInstant().toEpochMilli();

            if (deviceLogRepository.existsByCompanyIdAndIdempotencyKey(companyId, idemKey)) {
                duplicates++;
                continue;
            }

            Optional<EmployeeBiometricMapping> mappingOpt = mappingRepository
                    .findByCompanyIdAndDeviceIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
                            companyId, device.getId(), item.getBiometricUserId())
                    .or(() -> mappingRepository.findFirstByCompanyIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
                            companyId, item.getBiometricUserId()));

            if (mappingOpt.isEmpty()) {
                failed++;
                String errMsg = "No active biometric mapping for biometricUserId=" + item.getBiometricUserId();
                errors.add(errMsg);
                deviceLogRepository.save(BiometricDeviceLog.builder()
                        .companyId(companyId)
                        .deviceId(device.getId())
                        .biometricUserId(item.getBiometricUserId())
                        .punchTime(item.getPunchTime())
                        .punchType(item.getPunchType() != null ? item.getPunchType() : PunchType.AUTO)
                        .offlineBatchId(request.getOfflineBatchId())
                        .idempotencyKey(idemKey)
                        .processingStatus("FAILED")
                        .rawPayload(objectMapper.valueToTree(item))
                        .errorMessage(errMsg)
                        .build());
                continue;
            }

            UUID employeeId = mappingOpt.get().getEmployeeId();
            Optional<AttendancePunch> existingPunch = punchRepository.findByCompanyIdAndIdempotencyKey(companyId, idemKey);
            AttendancePunch punch;
            if (existingPunch.isPresent()) {
                duplicates++;
                punch = existingPunch.get();
            } else {
                punch = punchRepository.save(AttendancePunch.builder()
                        .companyId(companyId)
                        .employeeId(employeeId)
                        .branchId(device.getBranchId())
                        .punchTime(item.getPunchTime())
                        .punchType(item.getPunchType() != null ? item.getPunchType() : PunchType.AUTO)
                        .source(PunchSource.BIOMETRIC)
                        .idempotencyKey(idemKey)
                        .build());
                processed++;
            }

            deviceLogRepository.save(BiometricDeviceLog.builder()
                    .companyId(companyId)
                    .deviceId(device.getId())
                    .employeeId(employeeId)
                    .punchId(punch.getId())
                    .biometricUserId(item.getBiometricUserId())
                    .punchTime(item.getPunchTime())
                    .punchType(item.getPunchType() != null ? item.getPunchType() : PunchType.AUTO)
                    .offlineBatchId(request.getOfflineBatchId())
                    .idempotencyKey(idemKey)
                    .processingStatus(existingPunch.isPresent() ? "DUPLICATE_IGNORED" : "PROCESSED")
                    .rawPayload(objectMapper.valueToTree(item))
                    .build());

            rollupTargets.add(Map.entry(employeeId, item.getPunchTime().toLocalDate()));
        }

        for (Map.Entry<UUID, LocalDate> target : rollupTargets) {
            attendanceRollupService.rollupAttendanceForDate(companyId, target.getKey(), target.getValue());
        }

        device.setStatus(DeviceStatus.ONLINE);
        device.setLastSyncAt(OffsetDateTime.now());
        device.setLastErrorMessage(errors.isEmpty() ? null : String.join("; ", errors));
        deviceRepository.save(device);

        BiometricWebhookPushResponse response = BiometricWebhookPushResponse.builder()
                .deviceId(device.getId())
                .deviceCode(device.getDeviceCode())
                .receivedCount(items.size())
                .processedCount(processed)
                .duplicateCount(duplicates)
                .failedCount(failed)
                .errors(errors)
                .build();
        log.info("Processed biometric webhook push: companyId={}, deviceCode={}, received={}, processed={}, duplicates={}, failed={}",
                companyId, device.getDeviceCode(), items.size(), processed, duplicates, failed);
        return ResponseEntity.ok(ApiResponse.ok(response, "Biometric webhook processed"));
    }

    private BiometricDevice resolveDevice(BiometricWebhookPushRequest request, UUID headerCompanyId) {
        UUID companyId = request.getCompanyId() != null ? request.getCompanyId() : headerCompanyId;
        if (request.getDeviceId() != null) {
            return (companyId != null
                    ? deviceRepository.findByIdAndCompanyIdAndIsDeletedFalse(request.getDeviceId(), companyId)
                    : deviceRepository.findByIdAndIsDeletedFalse(request.getDeviceId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Biometric device not found: " + request.getDeviceId()));
        }
        if (StringUtils.hasText(request.getDeviceCode())) {
            return (companyId != null
                    ? deviceRepository.findByCompanyIdAndDeviceCodeAndIsDeletedFalse(companyId, request.getDeviceCode())
                    : deviceRepository.findByDeviceCodeAndIsDeletedFalse(request.getDeviceCode()))
                    .orElseThrow(() -> new ResourceNotFoundException("Biometric device not found: " + request.getDeviceCode()));
        }
        throw new BusinessRuleException("deviceId or deviceCode is required");
    }

    private List<BiometricWebhookPushRequest.PunchItem> extractItems(BiometricWebhookPushRequest request) {
        if (request.getPunches() != null && !request.getPunches().isEmpty()) {
            return request.getPunches();
        }
        if (StringUtils.hasText(request.getBiometricUserId()) && request.getPunchTime() != null) {
            BiometricWebhookPushRequest.PunchItem single = new BiometricWebhookPushRequest.PunchItem();
            single.setBiometricUserId(request.getBiometricUserId());
            single.setPunchTime(request.getPunchTime());
            single.setPunchType(request.getPunchType() != null ? request.getPunchType() : PunchType.AUTO);
            single.setIdempotencyKey(request.getIdempotencyKey());
            return List.of(single);
        }
        throw new BusinessRuleException("At least one punch item is required");
    }
}
