package com.mark2.hrms.attendance.service;

import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.entity.HrCompanySettings;
import com.mark2.hrms.org.repository.BranchRepository;
import com.mark2.hrms.org.repository.HrCompanySettingsRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GeofenceValidationService {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final int DEFAULT_RADIUS_METERS = 150;

    private final BranchRepository branchRepository;
    private final HrCompanySettingsRepository companySettingsRepository;

    @Getter
    @Builder
    public static class GeofenceResult {
        private final boolean allowed;
        private final String geofenceStatus;
        private final String reason;
        private final Double distanceMeters;
        private final Integer allowedRadiusMeters;
        private final UUID branchId;
    }

    public GeofenceResult validate(UUID companyId, Employee employee, UUID explicitBranchId, Double userLat, Double userLng) {
        HrCompanySettings settings = companySettingsRepository.findByCompanyId(companyId).orElse(null);
        boolean geofencingEnabled = settings != null && Boolean.TRUE.equals(settings.getGeofencingEnabled());
        int defaultRadius = (settings != null && settings.getDefaultGeofenceRadiusMeters() != null && settings.getDefaultGeofenceRadiusMeters() > 0)
                ? settings.getDefaultGeofenceRadiusMeters()
                : DEFAULT_RADIUS_METERS;

        Branch targetBranch = resolveTargetBranch(companyId, employee, explicitBranchId);
        int effectiveRadius = (targetBranch != null && targetBranch.getGeofenceRadiusMeters() != null && targetBranch.getGeofenceRadiusMeters() > 0)
                ? targetBranch.getGeofenceRadiusMeters()
                : defaultRadius;
        UUID targetBranchId = targetBranch != null ? targetBranch.getId() : null;

        if (!geofencingEnabled || targetBranch == null || targetBranch.getLatitude() == null || targetBranch.getLongitude() == null) {
            return GeofenceResult.builder()
                    .allowed(true)
                    .geofenceStatus("NOT_CONFIGURED")
                    .allowedRadiusMeters(effectiveRadius)
                    .branchId(targetBranchId)
                    .build();
        }

        if (employee != null && Boolean.TRUE.equals(employee.getGeofenceExempt())) {
            return GeofenceResult.builder()
                    .allowed(true)
                    .geofenceStatus("EXEMPT")
                    .allowedRadiusMeters(effectiveRadius)
                    .branchId(targetBranchId)
                    .build();
        }

        if (userLat == null || userLng == null) {
            return GeofenceResult.builder()
                    .allowed(false)
                    .geofenceStatus("LOCATION_REQUIRED")
                    .reason("LOCATION_REQUIRED")
                    .allowedRadiusMeters(effectiveRadius)
                    .branchId(targetBranchId)
                    .build();
        }

        double rawDistance = haversineDistanceMeters(userLat, userLng, targetBranch.getLatitude(), targetBranch.getLongitude());
        double roundedDistance = Math.round(rawDistance * 100.0) / 100.0;

        if (roundedDistance > effectiveRadius) {
            return GeofenceResult.builder()
                    .allowed(false)
                    .geofenceStatus("OUTSIDE")
                    .reason("OUTSIDE_GEOFENCE")
                    .distanceMeters(roundedDistance)
                    .allowedRadiusMeters(effectiveRadius)
                    .branchId(targetBranchId)
                    .build();
        }

        return GeofenceResult.builder()
                .allowed(true)
                .geofenceStatus("INSIDE")
                .distanceMeters(roundedDistance)
                .allowedRadiusMeters(effectiveRadius)
                .branchId(targetBranchId)
                .build();
    }

    public double haversineDistanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    private Branch resolveTargetBranch(UUID companyId, Employee employee, UUID explicitBranchId) {
        UUID candidateId = explicitBranchId != null
                ? explicitBranchId
                : (employee != null ? employee.getBranchId() : null);

        if (candidateId != null) {
            Optional<Branch> branchOpt = branchRepository.findByIdAndCompanyIdAndIsDeletedFalse(candidateId, companyId);
            if (branchOpt.isPresent()) {
                return branchOpt.get();
            }
        }

        List<Branch> activeBranches = branchRepository
                .findAllByCompanyIdAndIsDeletedFalseAndIsActiveTrueOrderByIsHeadOfficeDescCreatedAtAsc(companyId);
        if (activeBranches != null) {
            for (Branch b : activeBranches) {
                if (b.getLatitude() != null && b.getLongitude() != null) {
                    return b;
                }
            }
            if (!activeBranches.isEmpty()) {
                return activeBranches.get(0);
            }
        }
        return null;
    }
}
