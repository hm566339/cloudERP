package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.request.AutoCheckInRequest;
import com.mark2.hrms.attendance.dto.response.AutoCheckInResponse;
import com.mark2.hrms.attendance.entity.AttendancePunch;
import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.attendance.repository.AttendancePunchRepository;
import com.mark2.hrms.attendance.repository.AttendanceRecordRepository;
import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.common.enums.PunchType;
import com.mark2.hrms.config.security.AuthenticatedUser;
import com.mark2.hrms.config.security.CurrentUserContext;
import com.mark2.hrms.config.security.SsoAuthorities;
import com.mark2.hrms.config.security.SsoTokenVerifyResponse;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.org.entity.HrCompanySettings;
import com.mark2.hrms.org.entity.Shift;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import com.mark2.hrms.org.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutoCheckInService {

    private static final Set<String> HR_MODULE_NAMES = Set.of("HR", "HRMS", "PAYROLL", "HUMAN_RESOURCES");
    private static final Set<String> HR_FEATURE_CODES = Set.of(
            "HR_ORG", "EMPLOYEES", "ATTENDANCE", "FACE_BIOMETRIC", "LEAVE", "HOLIDAYS",
            "PAYROLL", "FNF_SETTLEMENTS", "PAYSLIPS", "ESS", "WORKFORCE", "HR_REPORTS", "HR_AUDIT_LOGS"
    );

    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository recordRepository;
    private final AttendancePunchRepository punchRepository;
    private final ShiftRepository shiftRepository;
    private final HrCompanySettingsRepository companySettingsRepository;
    private final GeofenceValidationService geofenceValidationService;
    private final AttendanceRollupService rollupService;

    @Transactional
    public AutoCheckInResponse autoCheckInForUser(UUID companyId, UUID userId, String usernameOrEmail) {
        return autoCheckInForUser(companyId, userId, usernameOrEmail, null);
    }

    @Transactional
    public AutoCheckInResponse autoCheckInForUser(UUID companyId, UUID userId, String usernameOrEmail,
                                                    AutoCheckInRequest request) {
        if (companyId == null) {
            return AutoCheckInResponse.builder()
                    .checkedIn(false)
                    .alreadyCheckedIn(false)
                    .status("SKIPPED")
                    .reason("NO_COMPANY_CONTEXT")
                    .build();
        }

        if (!hasHrModuleEntitlement()) {
            log.debug("Auto check-in skipped: companyId={} is not subscribed to HR/Payroll module", companyId);
            return AutoCheckInResponse.builder()
                    .checkedIn(false)
                    .alreadyCheckedIn(false)
                    .status("SKIPPED")
                    .reason("HR_MODULE_NOT_SUBSCRIBED")
                    .build();
        }

        Optional<Employee> empOpt = resolveEmployeeForUser(companyId, userId, usernameOrEmail);

        if (empOpt.isEmpty()) {
            log.debug("Auto check-in skipped: no active Employee profile for companyId={}, userId={}", companyId, userId);
            return AutoCheckInResponse.builder()
                    .checkedIn(false)
                    .alreadyCheckedIn(false)
                    .status("SKIPPED")
                    .reason("NO_EMPLOYEE_PROFILE")
                    .build();
        }

        Employee employee = empOpt.get();
        ZoneOffset zoneOffset = ZoneOffset.UTC;
        OffsetDateTime now = OffsetDateTime.now(zoneOffset);
        LocalDate today = now.toLocalDate();

        Optional<AttendanceRecord> existingOpt = recordRepository
                .findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, employee.getId(), today);
        if (existingOpt.isPresent()) {
            AttendanceRecord existing = existingOpt.get();
            return AutoCheckInResponse.builder()
                    .checkedIn(false)
                    .alreadyCheckedIn(true)
                    .attendanceRecordId(existing.getId())
                    .employeeId(employee.getId())
                    .attendanceDate(today)
                    .checkInTime(existing.getCheckInTime())
                    .status(existing.getStatus() != null ? existing.getStatus().name() : AttendanceStatus.PRESENT.name())
                    .reason("ALREADY_CHECKED_IN")
                    .build();
        }

        Double lat = request != null ? request.getLatitude() : null;
        Double lng = request != null ? request.getLongitude() : null;
        Double accuracy = request != null ? request.getAccuracyMeters() : null;

        GeofenceValidationService.GeofenceResult geo = geofenceValidationService.validate(
                companyId, employee, employee.getBranchId(), lat, lng);
        if (!geo.isAllowed()) {
            log.info("Auto check-in skipped due to geofence: companyId={}, employeeId={}, reason={}, distance={}m, radius={}m",
                    companyId, employee.getId(), geo.getReason(), geo.getDistanceMeters(), geo.getAllowedRadiusMeters());
            return AutoCheckInResponse.builder()
                    .checkedIn(false)
                    .alreadyCheckedIn(false)
                    .employeeId(employee.getId())
                    .attendanceDate(today)
                    .status("SKIPPED")
                    .reason(geo.getReason())
                    .distanceMeters(geo.getDistanceMeters())
                    .allowedRadiusMeters(geo.getAllowedRadiusMeters())
                    .geofenceStatus(geo.getGeofenceStatus())
                    .branchId(geo.getBranchId())
                    .build();
        }

        Shift shift = resolveShift(companyId, employee);
        LocalTime shiftStart = shift != null && shift.getStartTime() != null ? shift.getStartTime() : LocalTime.of(9, 0);
        LocalTime shiftEnd = shift != null && shift.getEndTime() != null ? shift.getEndTime() : LocalTime.of(18, 0);
        int graceMinutes = shift != null && shift.getGraceMinutes() != null ? shift.getGraceMinutes() : 15;

        OffsetDateTime shiftStartAt = OffsetDateTime.of(today, shiftStart, zoneOffset);
        LocalDate endDate = (shift != null && Boolean.TRUE.equals(shift.getIsNightShift())) || !shiftEnd.isAfter(shiftStart)
                ? today.plusDays(1)
                : today;
        OffsetDateTime shiftEndAt = OffsetDateTime.of(endDate, shiftEnd, zoneOffset);

        int lateMinutes = 0;
        if (now.isAfter(shiftStartAt.plusMinutes(graceMinutes))) {
            lateMinutes = (int) Duration.between(shiftStartAt, now).toMinutes();
        }

        AttendanceRecord record = AttendanceRecord.builder()
                .employeeId(employee.getId())
                .attendanceDate(today)
                .branchId(geo.getBranchId() != null ? geo.getBranchId() : employee.getBranchId())
                .shiftId(shift != null ? shift.getId() : null)
                .shiftStartAt(shiftStartAt)
                .shiftEndAt(shiftEndAt)
                .checkInTime(now)
                .checkInSource(PunchSource.WEB_ESS)
                .totalPunchCount(1)
                .lateMinutes(Math.max(0, lateMinutes))
                .earlyDepartureMinutes(0)
                .workingHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .overtimeHours(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .isMissingPunch(false)
                .status(lateMinutes > 0 ? AttendanceStatus.LATE : AttendanceStatus.PRESENT)
                .remarks("Auto check-in on login")
                .build();
        record.setCompanyId(companyId);
        AttendanceRecord savedRecord = recordRepository.save(record);

        AttendancePunch punch = AttendancePunch.builder()
                .companyId(companyId)
                .employeeId(employee.getId())
                .attendanceRecordId(savedRecord.getId())
                .branchId(geo.getBranchId())
                .punchTime(now)
                .punchType(PunchType.IN)
                .punchSequence(1)
                .source(PunchSource.WEB_ESS)
                .idempotencyKey("auto-checkin:" + employee.getId() + ":" + today)
                .isDuplicateIgnored(false)
                .latitude(lat)
                .longitude(lng)
                .accuracyMeters(accuracy)
                .distanceMeters(geo.getDistanceMeters())
                .geofenceStatus(geo.getGeofenceStatus())
                .build();
        AttendancePunch savedPunch = punchRepository.save(punch);

        log.info("Auto check-in recorded on login: companyId={}, employeeId={}, date={}, status={}, geofenceStatus={}",
                companyId, employee.getId(), today, savedRecord.getStatus(), geo.getGeofenceStatus());

        return AutoCheckInResponse.builder()
                .checkedIn(true)
                .alreadyCheckedIn(false)
                .punchId(savedPunch != null ? savedPunch.getId() : null)
                .attendanceRecordId(savedRecord.getId())
                .employeeId(employee.getId())
                .attendanceDate(today)
                .checkInTime(now)
                .status(savedRecord.getStatus().name())
                .reason("CHECKED_IN")
                .distanceMeters(geo.getDistanceMeters())
                .allowedRadiusMeters(geo.getAllowedRadiusMeters())
                .geofenceStatus(geo.getGeofenceStatus())
                .branchId(geo.getBranchId())
                .build();
    }

    @Transactional
    public AutoCheckInResponse autoCheckOutForUser(UUID companyId, UUID userId, String usernameOrEmail,
                                                     AutoCheckInRequest request) {
        if (companyId == null) {
            log.warn("Auto check-out skipped: NO_COMPANY_CONTEXT (userId={})", userId);
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(false)
                    .status("SKIPPED")
                    .reason("NO_COMPANY_CONTEXT")
                    .build();
        }

        if (!hasHrModuleEntitlement()) {
            log.info("Auto check-out skipped: HR_MODULE_NOT_SUBSCRIBED for companyId={}, userId={}", companyId, userId);
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(false)
                    .status("SKIPPED")
                    .reason("HR_MODULE_NOT_SUBSCRIBED")
                    .build();
        }

        Optional<Employee> empOpt = resolveEmployeeForUser(companyId, userId, usernameOrEmail);
        if (empOpt.isEmpty()) {
            log.info("Auto check-out skipped: NO_EMPLOYEE_PROFILE for companyId={}, userId={}", companyId, userId);
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(false)
                    .status("SKIPPED")
                    .reason("NO_EMPLOYEE_PROFILE")
                    .build();
        }

        Employee employee = empOpt.get();
        ZoneOffset zoneOffset = ZoneOffset.UTC;
        OffsetDateTime now = OffsetDateTime.now(zoneOffset);
        LocalDate today = now.toLocalDate();
        String idempotencyKey = "auto-checkout:" + employee.getId() + ":" + today;

        Optional<AttendancePunch> existingPunchOpt = punchRepository
                .findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey);
        if (existingPunchOpt.isPresent()) {
            AttendancePunch existingPunch = existingPunchOpt.get();
            log.info("Auto check-out skipped (idempotent): ALREADY_CHECKED_OUT companyId={}, employeeId={}, punchId={}",
                    companyId, employee.getId(), existingPunch.getId());
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(true)
                    .punchId(existingPunch.getId())
                    .attendanceRecordId(existingPunch.getAttendanceRecordId())
                    .employeeId(employee.getId())
                    .attendanceDate(today)
                    .checkOutTime(existingPunch.getPunchTime())
                    .status("PRESENT")
                    .reason("ALREADY_CHECKED_OUT")
                    .branchId(existingPunch.getBranchId())
                    .build();
        }

        Optional<AttendanceRecord> existingOpt = recordRepository
                .findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, employee.getId(), today);
        if (existingOpt.isEmpty() || existingOpt.get().getCheckInTime() == null) {
            OffsetDateTime dayStart = today.atStartOfDay().atOffset(zoneOffset);
            OffsetDateTime dayEnd = today.plusDays(1).atStartOfDay().atOffset(zoneOffset);
            boolean hasOpenInPunch = punchRepository
                    .findAllByCompanyIdAndEmployeeIdAndPunchTimeBetweenOrderByPunchTimeAsc(
                            companyId, employee.getId(), dayStart, dayEnd)
                    .stream()
                    .anyMatch(p -> !Boolean.TRUE.equals(p.getIsDuplicateIgnored()) && p.getPunchType() == PunchType.IN);
            if (hasOpenInPunch) {
                existingOpt = Optional.ofNullable(rollupService.rollupAttendanceForDate(companyId, employee.getId(), today));
            }
        }
        if (existingOpt.isEmpty() || existingOpt.get().getCheckInTime() == null) {
            log.info("Auto check-out skipped: NO_OPEN_CHECKIN for companyId={}, employeeId={}, date={}",
                    companyId, employee.getId(), today);
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(false)
                    .employeeId(employee.getId())
                    .attendanceDate(today)
                    .status("SKIPPED")
                    .reason("NO_OPEN_CHECKIN")
                    .build();
        }

        AttendanceRecord record = existingOpt.get();
        if (record.getCheckOutTime() != null) {
            log.info("Auto check-out skipped: ALREADY_CHECKED_OUT on recordId={} for companyId={}, employeeId={}",
                    record.getId(), companyId, employee.getId());
            return AutoCheckInResponse.builder()
                    .checkedOut(false)
                    .alreadyCheckedOut(true)
                    .attendanceRecordId(record.getId())
                    .employeeId(employee.getId())
                    .attendanceDate(today)
                    .checkInTime(record.getCheckInTime())
                    .checkOutTime(record.getCheckOutTime())
                    .status(record.getStatus() != null ? record.getStatus().name() : AttendanceStatus.PRESENT.name())
                    .reason("ALREADY_CHECKED_OUT")
                    .branchId(record.getBranchId())
                    .build();
        }

        Double lat = request != null ? request.getLatitude() : null;
        Double lng = request != null ? request.getLongitude() : null;
        Double accuracy = request != null ? request.getAccuracyMeters() : null;
        UUID targetBranchId = record.getBranchId() != null ? record.getBranchId() : employee.getBranchId();

        GeofenceValidationService.GeofenceResult geo;
        try {
            geo = geofenceValidationService.validate(companyId, employee, targetBranchId, lat, lng);
            if (!geo.isAllowed()) {
                log.warn("Auto check-out non-blocking geofence notice: companyId={}, employeeId={}, status={}, distanceMeters={}",
                        companyId, employee.getId(), geo.getGeofenceStatus(), geo.getDistanceMeters());
            }
        } catch (Exception ex) {
            log.warn("Auto check-out geofence check failed (non-blocking): companyId={}, employeeId={}, error={}",
                    companyId, employee.getId(), ex.getMessage());
            geo = GeofenceValidationService.GeofenceResult.builder()
                    .allowed(true)
                    .geofenceStatus("NOT_CONFIGURED")
                    .branchId(targetBranchId)
                    .build();
        }

        int existingPunchCount = record.getTotalPunchCount() != null ? record.getTotalPunchCount() : 1;
        AttendancePunch outPunch = AttendancePunch.builder()
                .companyId(companyId)
                .employeeId(employee.getId())
                .attendanceRecordId(record.getId())
                .branchId(geo.getBranchId() != null ? geo.getBranchId() : targetBranchId)
                .punchTime(now)
                .punchType(PunchType.OUT)
                .punchSequence(existingPunchCount + 1)
                .source(PunchSource.WEB_ESS)
                .idempotencyKey(idempotencyKey)
                .isDuplicateIgnored(false)
                .latitude(lat)
                .longitude(lng)
                .accuracyMeters(accuracy)
                .distanceMeters(geo.getDistanceMeters())
                .geofenceStatus(geo.getGeofenceStatus())
                .build();
        AttendancePunch savedOutPunch = punchRepository.save(outPunch);

        AttendanceRecord updatedRecord = rollupService.rollupAttendanceForDate(companyId, employee.getId(), today);
        log.info("Auto check-out recorded on logout: companyId={}, employeeId={}, punchId={}, date={}, status={}, workingHours={}",
                companyId, employee.getId(), savedOutPunch != null ? savedOutPunch.getId() : null, today, updatedRecord.getStatus(), updatedRecord.getWorkingHours());

        return AutoCheckInResponse.builder()
                .checkedOut(true)
                .alreadyCheckedOut(false)
                .punchId(savedOutPunch != null ? savedOutPunch.getId() : null)
                .attendanceRecordId(updatedRecord.getId())
                .employeeId(employee.getId())
                .attendanceDate(today)
                .checkInTime(updatedRecord.getCheckInTime())
                .checkOutTime(updatedRecord.getCheckOutTime() != null ? updatedRecord.getCheckOutTime() : now)
                .status(updatedRecord.getStatus() != null ? updatedRecord.getStatus().name() : AttendanceStatus.PRESENT.name())
                .reason(geo.isAllowed() ? "CHECKED_OUT" : "CHECKED_OUT_OUTSIDE_GEOFENCE")
                .distanceMeters(geo.getDistanceMeters())
                .allowedRadiusMeters(geo.getAllowedRadiusMeters())
                .geofenceStatus(geo.getGeofenceStatus())
                .branchId(outPunch.getBranchId())
                .build();
    }

    private Optional<Employee> resolveEmployeeForUser(UUID companyId, UUID userId, String usernameOrEmail) {
        Optional<Employee> empOpt = Optional.empty();
        if (userId != null) {
            empOpt = employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId);
        }
        if (empOpt.isEmpty() && StringUtils.hasText(usernameOrEmail) && usernameOrEmail.contains("@")) {
            empOpt = employeeRepository.findFirstByCompanyIdAndWorkEmailIgnoreCaseAndIsDeletedFalse(
                    companyId, usernameOrEmail.trim());
        }
        return empOpt;
    }

    private Shift resolveShift(UUID companyId, Employee employee) {
        if (employee.getDefaultShiftId() != null) {
            Optional<Shift> empShift = shiftRepository.findByIdAndCompanyIdAndIsDeletedFalse(employee.getDefaultShiftId(), companyId);
            if (empShift.isPresent()) return empShift.get();
        }
        Optional<HrCompanySettings> settings = companySettingsRepository.findByCompanyId(companyId);
        if (settings.isPresent() && settings.get().getDefaultShiftId() != null) {
            return shiftRepository.findByIdAndCompanyIdAndIsDeletedFalse(settings.get().getDefaultShiftId(), companyId)
                    .orElse(null);
        }
        return null;
    }

    private boolean hasHrModuleEntitlement() {
        String accessMode = CurrentUserContext.getAccessMode();
        if ("BLOCKED".equalsIgnoreCase(accessMode) || "READ_ONLY".equalsIgnoreCase(accessMode)) {
            return false;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        if (SsoAuthorities.isSystemService(authorities)) {
            return true;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthenticatedUser authUser) {
            if (authUser.getActiveFeatures() != null) {
                for (String feature : authUser.getActiveFeatures()) {
                    if (feature != null && HR_FEATURE_CODES.contains(feature.trim().toUpperCase(Locale.ROOT))) {
                        return true;
                    }
                }
            }
            for (SsoTokenVerifyResponse.SsoPermission p : authUser.activeAndAllowedPermissions()) {
                String mod = SsoAuthorities.normalize(p.getModuleName());
                String feat = SsoAuthorities.normalize(p.getFeatureCode());
                if ((mod != null && HR_MODULE_NAMES.contains(mod))
                        || (feat != null && HR_FEATURE_CODES.contains(feat))) {
                    return true;
                }
            }
        }

        if (authorities != null) {
            for (GrantedAuthority auth : authorities) {
                if (auth == null || auth.getAuthority() == null) continue;
                String val = auth.getAuthority().trim().toUpperCase(Locale.ROOT);
                for (String mod : HR_MODULE_NAMES) {
                    if (val.startsWith("MODULE_" + mod + "_")) {
                        return true;
                    }
                }
                for (String feat : HR_FEATURE_CODES) {
                    if (val.equals("FEATURE_" + feat) || val.startsWith("FEATURE_" + feat + "_ACTION_")) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}
