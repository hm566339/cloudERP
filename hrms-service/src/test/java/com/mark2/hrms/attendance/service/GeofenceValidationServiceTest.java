package com.mark2.hrms.attendance.service;

import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.entity.HrCompanySettings;
import com.mark2.hrms.org.repository.BranchRepository;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeofenceValidationServiceTest {

    @Mock private BranchRepository branchRepository;
    @Mock private HrCompanySettingsRepository companySettingsRepository;

    private GeofenceValidationService service;

    @BeforeEach
    void setUp() {
        service = new GeofenceValidationService(branchRepository, companySettingsRepository);
    }

    @Test
    void validate_allowsWhenInsideBranchRadius() {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Employee emp = Employee.builder().branchId(branchId).geofenceExempt(false).build();
        Branch branch = Branch.builder().latitude(28.6139).longitude(77.2090).geofenceRadiusMeters(150).build();
        branch.setId(branchId);
        HrCompanySettings settings = HrCompanySettings.builder().geofencingEnabled(true).defaultGeofenceRadiusMeters(150).build();

        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(settings));
        when(branchRepository.findByIdAndCompanyIdAndIsDeletedFalse(branchId, companyId)).thenReturn(Optional.of(branch));

        // ~50m away from branch
        GeofenceValidationService.GeofenceResult result = service.validate(companyId, emp, branchId, 28.6143, 77.2092);

        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getGeofenceStatus()).isEqualTo("INSIDE");
        assertThat(result.getDistanceMeters()).isLessThanOrEqualTo(150.0);
    }

    @Test
    void validate_rejectsWhenOutsideBranchRadius() {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Employee emp = Employee.builder().branchId(branchId).geofenceExempt(false).build();
        Branch branch = Branch.builder().latitude(28.6139).longitude(77.2090).geofenceRadiusMeters(150).build();
        branch.setId(branchId);
        HrCompanySettings settings = HrCompanySettings.builder().geofencingEnabled(true).defaultGeofenceRadiusMeters(150).build();

        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(settings));
        when(branchRepository.findByIdAndCompanyIdAndIsDeletedFalse(branchId, companyId)).thenReturn(Optional.of(branch));

        // ~1.5 km away
        GeofenceValidationService.GeofenceResult result = service.validate(companyId, emp, branchId, 28.6270, 77.2090);

        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getGeofenceStatus()).isEqualTo("OUTSIDE");
        assertThat(result.getReason()).isEqualTo("OUTSIDE_GEOFENCE");
        assertThat(result.getDistanceMeters()).isGreaterThan(150.0);
        assertThat(result.getAllowedRadiusMeters()).isEqualTo(150);
    }

    @Test
    void validate_rejectsMissingCoordinatesWhenGeofencingEnabled() {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Employee emp = Employee.builder().branchId(branchId).geofenceExempt(false).build();
        Branch branch = Branch.builder().latitude(28.6139).longitude(77.2090).geofenceRadiusMeters(150).build();
        branch.setId(branchId);
        HrCompanySettings settings = HrCompanySettings.builder().geofencingEnabled(true).defaultGeofenceRadiusMeters(150).build();

        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(settings));
        when(branchRepository.findByIdAndCompanyIdAndIsDeletedFalse(branchId, companyId)).thenReturn(Optional.of(branch));

        GeofenceValidationService.GeofenceResult result = service.validate(companyId, emp, branchId, null, null);

        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getReason()).isEqualTo("LOCATION_REQUIRED");
    }

    @Test
    void validate_allowsExemptEmployeeOrDisabledGeofencing() {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        Employee exemptEmp = Employee.builder().branchId(branchId).geofenceExempt(true).build();
        Branch branch = Branch.builder().latitude(28.6139).longitude(77.2090).geofenceRadiusMeters(150).build();
        branch.setId(branchId);
        HrCompanySettings enabledSettings = HrCompanySettings.builder().geofencingEnabled(true).defaultGeofenceRadiusMeters(150).build();

        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(enabledSettings));
        when(branchRepository.findByIdAndCompanyIdAndIsDeletedFalse(branchId, companyId)).thenReturn(Optional.of(branch));

        GeofenceValidationService.GeofenceResult exemptResult = service.validate(companyId, exemptEmp, branchId, null, null);
        assertThat(exemptResult.isAllowed()).isTrue();
        assertThat(exemptResult.getGeofenceStatus()).isEqualTo("EXEMPT");

        HrCompanySettings disabledSettings = HrCompanySettings.builder().geofencingEnabled(false).defaultGeofenceRadiusMeters(150).build();
        when(companySettingsRepository.findByCompanyId(companyId)).thenReturn(Optional.of(disabledSettings));
        Employee normalEmp = Employee.builder().branchId(branchId).geofenceExempt(false).build();

        GeofenceValidationService.GeofenceResult disabledResult = service.validate(companyId, normalEmp, branchId, null, null);
        assertThat(disabledResult.isAllowed()).isTrue();
        assertThat(disabledResult.getGeofenceStatus()).isEqualTo("NOT_CONFIGURED");
    }
}
