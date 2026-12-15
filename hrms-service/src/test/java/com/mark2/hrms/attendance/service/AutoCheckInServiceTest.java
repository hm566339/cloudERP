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
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import com.mark2.hrms.org.repository.ShiftRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutoCheckInServiceTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private AttendanceRecordRepository recordRepository;
    @Mock private AttendancePunchRepository punchRepository;
    @Mock private ShiftRepository shiftRepository;
    @Mock private HrCompanySettingsRepository companySettingsRepository;
    @Mock private GeofenceValidationService geofenceValidationService;
    @Mock private AttendanceRollupService rollupService;

    private AutoCheckInService service;

    @BeforeEach
    void setUp() {
        service = new AutoCheckInService(
                employeeRepository,
                recordRepository,
                punchRepository,
                shiftRepository,
                companySettingsRepository,
                geofenceValidationService,
                rollupService
        );
        lenient().when(geofenceValidationService.validate(any(), any(), any(), any(), any()))
                .thenReturn(GeofenceValidationService.GeofenceResult.builder()
                        .allowed(true)
                        .geofenceStatus("NOT_CONFIGURED")
                        .allowedRadiusMeters(150)
                        .build());
        AuthenticatedUser hrUser = AuthenticatedUser.builder()
                .userId(UUID.randomUUID())
                .username("riya@company.com")
                .accessMode("FULL")
                .activeFeatures(Set.of("ATTENDANCE", "ESS"))
                .permissions(List.of())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(hrUser, null, List.of(new SimpleGrantedAuthority("FEATURE_ATTENDANCE")))
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
    }

    @Test
    void autoCheckInForUser_createsAttendanceRecordAndPunchOnFirstLogin() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();

        Employee emp = Employee.builder().authUserId(userId).fullName("Riya Sharma").build();
        emp.setId(empId);
        emp.setCompanyId(companyId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(
                eq(companyId), eq(empId), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());
        when(recordRepository.save(any(AttendanceRecord.class))).thenAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        AutoCheckInResponse res = service.autoCheckInForUser(companyId, userId, "riya@company.com");

        assertThat(res.isCheckedIn()).isTrue();
        assertThat(res.isAlreadyCheckedIn()).isFalse();
        assertThat(res.getEmployeeId()).isEqualTo(empId);
        assertThat(res.getReason()).isEqualTo("CHECKED_IN");

        ArgumentCaptor<AttendanceRecord> recCaptor = ArgumentCaptor.forClass(AttendanceRecord.class);
        verify(recordRepository).save(recCaptor.capture());
        assertThat(recCaptor.getValue().getCheckInSource()).isEqualTo(PunchSource.WEB_ESS);
        assertThat(recCaptor.getValue().getIsMissingPunch()).isFalse();

        ArgumentCaptor<AttendancePunch> punchCaptor = ArgumentCaptor.forClass(AttendancePunch.class);
        verify(punchRepository).save(punchCaptor.capture());
        assertThat(punchCaptor.getValue().getPunchType()).isEqualTo(PunchType.IN);
        assertThat(punchCaptor.getValue().getSource()).isEqualTo(PunchSource.WEB_ESS);
    }

    @Test
    void autoCheckInForUser_skipsDuplicateOnSubsequentSameDayLogin() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID recordId = UUID.randomUUID();

        Employee emp = Employee.builder().authUserId(userId).build();
        emp.setId(empId);

        AttendanceRecord existing = AttendanceRecord.builder()
                .employeeId(empId)
                .attendanceDate(LocalDate.now(ZoneOffset.UTC))
                .checkInTime(OffsetDateTime.now(ZoneOffset.UTC))
                .status(AttendanceStatus.PRESENT)
                .build();
        existing.setId(recordId);
        existing.setCompanyId(companyId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(
                eq(companyId), eq(empId), any(LocalDate.class)))
                .thenReturn(Optional.of(existing));

        AutoCheckInResponse res = service.autoCheckInForUser(companyId, userId, "riya@company.com");

        assertThat(res.isCheckedIn()).isFalse();
        assertThat(res.isAlreadyCheckedIn()).isTrue();
        assertThat(res.getAttendanceRecordId()).isEqualTo(recordId);
        assertThat(res.getReason()).isEqualTo("ALREADY_CHECKED_IN");
        verify(recordRepository, never()).save(any());
        verify(punchRepository, never()).save(any());
    }

    @Test
    void autoCheckInForUser_skipsGracefullyWhenNoEmployeeProfileExists() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.empty());

        AutoCheckInResponse res = service.autoCheckInForUser(companyId, userId, "sysadmin");

        assertThat(res.isCheckedIn()).isFalse();
        assertThat(res.isAlreadyCheckedIn()).isFalse();
        assertThat(res.getStatus()).isEqualTo("SKIPPED");
        assertThat(res.getReason()).isEqualTo("NO_EMPLOYEE_PROFILE");
        verifyNoInteractions(recordRepository, punchRepository);
    }

    @Test
    void autoCheckInForUser_skipsWhenHrModuleNotSubscribed() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        AuthenticatedUser nonHrUser = AuthenticatedUser.builder()
                .userId(userId)
                .username("sales@company.com")
                .accessMode("FULL")
                .activeFeatures(Set.of("SALES_QUOTATIONS", "ACCOUNT_LEDGER"))
                .permissions(List.of())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(nonHrUser, null, List.of(new SimpleGrantedAuthority("MODULE_SALES_ACTION_READ")))
        );

        AutoCheckInResponse res = service.autoCheckInForUser(companyId, userId, "sales@company.com");

        assertThat(res.isCheckedIn()).isFalse();
        assertThat(res.isAlreadyCheckedIn()).isFalse();
        assertThat(res.getStatus()).isEqualTo("SKIPPED");
        assertThat(res.getReason()).isEqualTo("HR_MODULE_NOT_SUBSCRIBED");
        verifyNoInteractions(employeeRepository, recordRepository, punchRepository);
    }

    @Test
    void autoCheckInForUser_skipsWhenOutsideGeofence() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();

        Employee emp = Employee.builder().authUserId(userId).build();
        emp.setId(empId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(
                eq(companyId), eq(empId), any(LocalDate.class)))
                .thenReturn(Optional.empty());
        when(geofenceValidationService.validate(eq(companyId), eq(emp), isNull(), eq(28.7000), eq(77.2000)))
                .thenReturn(GeofenceValidationService.GeofenceResult.builder()
                        .allowed(false)
                        .geofenceStatus("OUTSIDE")
                        .reason("OUTSIDE_GEOFENCE")
                        .distanceMeters(950.0)
                        .allowedRadiusMeters(150)
                        .build());

        AutoCheckInResponse res = service.autoCheckInForUser(
                companyId, userId, "riya@company.com",
                AutoCheckInRequest.builder().latitude(28.7000).longitude(77.2000).build());

        assertThat(res.isCheckedIn()).isFalse();
        assertThat(res.getStatus()).isEqualTo("SKIPPED");
        assertThat(res.getReason()).isEqualTo("OUTSIDE_GEOFENCE");
        assertThat(res.getDistanceMeters()).isEqualTo(950.0);
        verify(recordRepository, never()).save(any());
        verify(punchRepository, never()).save(any());
    }

    @Test
    void autoCheckOutForUser_createsOutPunchAndRollsUpAttendance() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID recordId = UUID.randomUUID();
        UUID punchId = UUID.randomUUID();
        LocalDate today = OffsetDateTime.now(ZoneOffset.UTC).toLocalDate();

        Employee emp = Employee.builder().authUserId(userId).fullName("Mohit Kumar").build();
        emp.setId(empId);
        emp.setCompanyId(companyId);

        AttendanceRecord openRecord = AttendanceRecord.builder()
                .employeeId(empId)
                .attendanceDate(today)
                .checkInTime(OffsetDateTime.now(ZoneOffset.UTC).minusHours(4))
                .totalPunchCount(1)
                .status(AttendanceStatus.PRESENT)
                .build();
        openRecord.setId(recordId);

        AttendanceRecord rolledRecord = AttendanceRecord.builder()
                .employeeId(empId)
                .attendanceDate(today)
                .checkInTime(openRecord.getCheckInTime())
                .checkOutTime(OffsetDateTime.now(ZoneOffset.UTC))
                .totalPunchCount(2)
                .status(AttendanceStatus.PRESENT)
                .build();
        rolledRecord.setId(recordId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(punchRepository.findByCompanyIdAndIdempotencyKey(companyId, "auto-checkout:" + empId + ":" + today))
                .thenReturn(Optional.empty());
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, empId, today))
                .thenReturn(Optional.of(openRecord));
        when(punchRepository.save(any(AttendancePunch.class))).thenAnswer(inv -> {
            AttendancePunch p = inv.getArgument(0);
            p.setId(punchId);
            return p;
        });
        when(rollupService.rollupAttendanceForDate(companyId, empId, today)).thenReturn(rolledRecord);

        AutoCheckInResponse res = service.autoCheckOutForUser(companyId, userId, "harshomohit3@gmail.com", null);

        assertThat(res.isCheckedOut()).isTrue();
        assertThat(res.isAlreadyCheckedOut()).isFalse();
        assertThat(res.getPunchId()).isEqualTo(punchId);
        assertThat(res.getReason()).isEqualTo("CHECKED_OUT");

        ArgumentCaptor<AttendancePunch> punchCaptor = ArgumentCaptor.forClass(AttendancePunch.class);
        verify(punchRepository).save(punchCaptor.capture());
        assertThat(punchCaptor.getValue().getPunchType()).isEqualTo(PunchType.OUT);
        assertThat(punchCaptor.getValue().getSource()).isEqualTo(PunchSource.WEB_ESS);
        assertThat(punchCaptor.getValue().getIdempotencyKey()).isEqualTo("auto-checkout:" + empId + ":" + today);
        verify(rollupService).rollupAttendanceForDate(companyId, empId, today);
    }

    @Test
    void autoCheckOutForUser_isIdempotentWhenAlreadyCheckedOut() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID existingPunchId = UUID.randomUUID();
        LocalDate today = OffsetDateTime.now(ZoneOffset.UTC).toLocalDate();

        Employee emp = Employee.builder().authUserId(userId).build();
        emp.setId(empId);

        AttendancePunch existingOut = AttendancePunch.builder()
                .employeeId(empId)
                .punchType(PunchType.OUT)
                .punchTime(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(5))
                .idempotencyKey("auto-checkout:" + empId + ":" + today)
                .build();
        existingOut.setId(existingPunchId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(punchRepository.findByCompanyIdAndIdempotencyKey(companyId, "auto-checkout:" + empId + ":" + today))
                .thenReturn(Optional.of(existingOut));

        AutoCheckInResponse res = service.autoCheckOutForUser(companyId, userId, "harshomohit3@gmail.com", null);

        assertThat(res.isCheckedOut()).isFalse();
        assertThat(res.isAlreadyCheckedOut()).isTrue();
        assertThat(res.getPunchId()).isEqualTo(existingPunchId);
        assertThat(res.getReason()).isEqualTo("ALREADY_CHECKED_OUT");
        verify(punchRepository, never()).save(any());
    }

    @Test
    void autoCheckOutForUser_recordsOutPunchEvenWhenOutsideGeofence() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID recordId = UUID.randomUUID();
        UUID punchId = UUID.randomUUID();
        LocalDate today = OffsetDateTime.now(ZoneOffset.UTC).toLocalDate();

        Employee emp = Employee.builder().authUserId(userId).build();
        emp.setId(empId);

        AttendanceRecord openRecord = AttendanceRecord.builder()
                .employeeId(empId)
                .attendanceDate(today)
                .checkInTime(OffsetDateTime.now(ZoneOffset.UTC).minusHours(2))
                .totalPunchCount(1)
                .status(AttendanceStatus.PRESENT)
                .build();
        openRecord.setId(recordId);

        when(employeeRepository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId))
                .thenReturn(Optional.of(emp));
        when(punchRepository.findByCompanyIdAndIdempotencyKey(companyId, "auto-checkout:" + empId + ":" + today))
                .thenReturn(Optional.empty());
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, empId, today))
                .thenReturn(Optional.of(openRecord));
        when(geofenceValidationService.validate(eq(companyId), eq(emp), isNull(), eq(28.7), eq(77.2)))
                .thenReturn(GeofenceValidationService.GeofenceResult.builder()
                        .allowed(false)
                        .geofenceStatus("OUTSIDE")
                        .distanceMeters(800.0)
                        .allowedRadiusMeters(150)
                        .build());
        when(punchRepository.save(any(AttendancePunch.class))).thenAnswer(inv -> {
            AttendancePunch p = inv.getArgument(0);
            p.setId(punchId);
            return p;
        });
        when(rollupService.rollupAttendanceForDate(companyId, empId, today)).thenReturn(openRecord);

        AutoCheckInResponse res = service.autoCheckOutForUser(
                companyId, userId, "harshomohit3@gmail.com",
                AutoCheckInRequest.builder().latitude(28.7).longitude(77.2).build());

        assertThat(res.isCheckedOut()).isTrue();
        assertThat(res.getPunchId()).isEqualTo(punchId);
        assertThat(res.getReason()).isEqualTo("CHECKED_OUT_OUTSIDE_GEOFENCE");
        verify(punchRepository).save(any(AttendancePunch.class));
    }
}
