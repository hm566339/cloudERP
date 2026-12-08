package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.controller.BiometricWebhookController;
import com.mark2.hrms.attendance.dto.request.BiometricWebhookPushRequest;
import com.mark2.hrms.attendance.dto.response.BiometricWebhookPushResponse;
import com.mark2.hrms.attendance.entity.AttendancePunch;
import com.mark2.hrms.attendance.entity.AttendanceRecord;
import com.mark2.hrms.attendance.entity.BiometricDevice;
import com.mark2.hrms.attendance.entity.BiometricDeviceLog;
import com.mark2.hrms.attendance.entity.EmployeeBiometricMapping;
import com.mark2.hrms.attendance.repository.AttendancePunchRepository;
import com.mark2.hrms.attendance.repository.AttendanceRecordRepository;
import com.mark2.hrms.attendance.repository.BiometricDeviceLogRepository;
import com.mark2.hrms.attendance.repository.BiometricDeviceRepository;
import com.mark2.hrms.attendance.repository.EmployeeBiometricMappingRepository;
import com.mark2.hrms.common.enums.AttendanceStatus;
import com.mark2.hrms.common.enums.PunchSource;
import com.mark2.hrms.common.enums.PunchType;
import com.mark2.hrms.common.security.HrmsCryptoService;
import com.mark2.hrms.common.web.ApiResponse;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.org.entity.Shift;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import com.mark2.hrms.org.repository.ShiftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceRollupAndWebhookTest {

    @Mock private AttendancePunchRepository punchRepository;
    @Mock private AttendanceRecordRepository recordRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ShiftRepository shiftRepository;
    @Mock private HrCompanySettingsRepository companySettingsRepository;

    @Mock private BiometricDeviceRepository deviceRepository;
    @Mock private EmployeeBiometricMappingRepository mappingRepository;
    @Mock private BiometricDeviceLogRepository deviceLogRepository;

    private AttendanceRollupService rollupService;
    private BiometricWebhookController webhookController;

    @BeforeEach
    void setUp() {
        rollupService = new AttendanceRollupService(
                punchRepository, recordRepository, employeeRepository, shiftRepository, companySettingsRepository);
        webhookController = new BiometricWebhookController(
                deviceRepository,
                mappingRepository,
                deviceLogRepository,
                punchRepository,
                rollupService,
                new HrmsCryptoService("test-master-key"),
                new ObjectMapper()
        );
    }

    @Test
    void rollupAttendanceForDate_computesWorkingHoursLateEarlyAndOvertime() {
        UUID companyId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        LocalDate workDate = LocalDate.of(2026, 12, 8);
        ZoneOffset ist = ZoneOffset.ofHoursMinutes(5, 30);

        Shift shift = Shift.builder()
                .code("DAY").name("Day Shift")
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0))
                .graceMinutes(15)
                .fullDayHours(new BigDecimal("8.00"))
                .halfDayHours(new BigDecimal("4.00"))
                .build();
        shift.setId(shiftId);

        Employee emp = Employee.builder().employeeCode("E1").firstName("Ravi").defaultShiftId(shiftId).build();
        emp.setId(empId);

        AttendancePunch inPunch = AttendancePunch.builder()
                .companyId(companyId).employeeId(empId)
                .punchTime(OffsetDateTime.of(workDate, LocalTime.of(9, 30), ist))
                .punchType(PunchType.IN).source(PunchSource.BIOMETRIC).idempotencyKey("k1").build();
        inPunch.setId(UUID.randomUUID());

        AttendancePunch outPunch = AttendancePunch.builder()
                .companyId(companyId).employeeId(empId)
                .punchTime(OffsetDateTime.of(workDate, LocalTime.of(18, 30), ist))
                .punchType(PunchType.OUT).source(PunchSource.BIOMETRIC).idempotencyKey("k2").build();
        outPunch.setId(UUID.randomUUID());

        when(punchRepository.findAllByCompanyIdAndEmployeeIdAndPunchTimeBetweenOrderByPunchTimeAsc(
                eq(companyId), eq(empId), any(), any())).thenReturn(List.of(inPunch, outPunch));
        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(empId, companyId)).thenReturn(Optional.of(emp));
        when(shiftRepository.findByIdAndCompanyIdAndIsDeletedFalse(shiftId, companyId)).thenReturn(Optional.of(shift));
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, empId, workDate))
                .thenReturn(Optional.empty());
        when(recordRepository.save(any(AttendanceRecord.class))).thenAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });

        AttendanceRecord result = rollupService.rollupAttendanceForDate(companyId, empId, workDate);

        assertThat(result.getCheckInTime()).isEqualTo(inPunch.getPunchTime());
        assertThat(result.getCheckOutTime()).isEqualTo(outPunch.getPunchTime());
        assertThat(result.getWorkingHours()).isEqualByComparingTo("9.00");
        assertThat(result.getLateMinutes()).isEqualTo(30);
        assertThat(result.getEarlyDepartureMinutes()).isEqualTo(0);
        assertThat(result.getOvertimeHours()).isEqualByComparingTo("1.00");
        assertThat(result.getStatus()).isEqualTo(AttendanceStatus.LATE);
        assertThat(result.getIsMissingPunch()).isFalse();
    }

    @Test
    void biometricWebhookPush_ingestsMappedPunchLogsUnmappedAndTriggersRollup() {
        UUID companyId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        LocalDate workDate = LocalDate.of(2026, 12, 8);
        ZoneOffset ist = ZoneOffset.ofHoursMinutes(5, 30);

        BiometricDevice device = BiometricDevice.builder()
                .deviceCode("BIO-GATE-1").deviceName("Main Gate").isActive(true).build();
        device.setId(deviceId);
        device.setCompanyId(companyId);

        EmployeeBiometricMapping mapping = EmployeeBiometricMapping.builder()
                .employeeId(empId).deviceId(deviceId).biometricUserId("101").isActive(true).build();

        BiometricWebhookPushRequest.PunchItem p1 = new BiometricWebhookPushRequest.PunchItem();
        p1.setBiometricUserId("101");
        p1.setPunchTime(OffsetDateTime.of(workDate, LocalTime.of(9, 5), ist));
        p1.setPunchType(PunchType.IN);
        p1.setIdempotencyKey("bio-101-in");

        BiometricWebhookPushRequest.PunchItem p2 = new BiometricWebhookPushRequest.PunchItem();
        p2.setBiometricUserId("999");
        p2.setPunchTime(OffsetDateTime.of(workDate, LocalTime.of(9, 10), ist));
        p2.setPunchType(PunchType.IN);
        p2.setIdempotencyKey("bio-999-in");

        BiometricWebhookPushRequest req = new BiometricWebhookPushRequest();
        req.setDeviceCode("BIO-GATE-1");
        req.setPunches(List.of(p1, p2));

        when(deviceRepository.findByDeviceCodeAndIsDeletedFalse("BIO-GATE-1")).thenReturn(Optional.of(device));
        when(deviceLogRepository.existsByCompanyIdAndIdempotencyKey(eq(companyId), anyString())).thenReturn(false);
        when(mappingRepository.findByCompanyIdAndDeviceIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
                companyId, deviceId, "101")).thenReturn(Optional.of(mapping));
        when(mappingRepository.findByCompanyIdAndDeviceIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
                companyId, deviceId, "999")).thenReturn(Optional.empty());
        when(mappingRepository.findFirstByCompanyIdAndBiometricUserIdAndIsActiveTrueAndIsDeletedFalse(
                companyId, "999")).thenReturn(Optional.empty());
        when(punchRepository.findByCompanyIdAndIdempotencyKey(companyId, "bio-101-in")).thenReturn(Optional.empty());
        when(punchRepository.save(any(AttendancePunch.class))).thenAnswer(inv -> {
            AttendancePunch p = inv.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            return p;
        });
        when(punchRepository.findAllByCompanyIdAndEmployeeIdAndPunchTimeBetweenOrderByPunchTimeAsc(
                eq(companyId), eq(empId), any(), any())).thenReturn(List.of());
        when(employeeRepository.findByIdAndCompanyIdAndIsDeletedFalse(empId, companyId)).thenReturn(Optional.empty());
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());
        when(recordRepository.findByCompanyIdAndEmployeeIdAndAttendanceDateAndIsDeletedFalse(companyId, empId, workDate))
                .thenReturn(Optional.empty());
        when(recordRepository.save(any(AttendanceRecord.class))).thenAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });

        ResponseEntity<ApiResponse<BiometricWebhookPushResponse>> resp = webhookController.push(null, null, req);

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        BiometricWebhookPushResponse body = resp.getBody().getData();
        assertThat(body.getReceivedCount()).isEqualTo(2);
        assertThat(body.getProcessedCount()).isEqualTo(1);
        assertThat(body.getFailedCount()).isEqualTo(1);
        assertThat(body.getErrors()).hasSize(1);
        verify(deviceLogRepository, times(2)).save(any(BiometricDeviceLog.class));
        verify(recordRepository, times(1)).save(any(AttendanceRecord.class));
    }
}
