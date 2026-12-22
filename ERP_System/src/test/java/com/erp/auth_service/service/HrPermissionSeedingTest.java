package com.erp.auth_service.service;

import com.erp.auth_service.dto.request.SyncPermissionsRequest;
import com.erp.auth_service.service.impl.PermissionServiceImpl;
import com.erp.auth_service.utility.PermissionAction;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HrPermissionSeedingTest {

    @Test
    @DisplayName("HR module aliases map cleanly to HR feature module")
    void testHrModuleNameMapping() {
        for (String alias : List.of("HR", "HRMS", "HR_PAYROLL", "HUMAN_RESOURCES", "hr")) {
            Set<String> mapped = PermissionServiceImpl.mapModuleNamesToFeatureModuleNames(List.of(alias));
            assertTrue(mapped.contains("HR"), "Expected HR in mapped modules for alias: " + alias);
            assertTrue(mapped.contains("CORE"));
            assertTrue(mapped.contains("SSO"));
        }
    }

    @Test
    @DisplayName("V21 Flyway migration seeds all 14 HR features and is idempotent")
    void testV21MigrationCoversAllHrFeatures() throws IOException {
        Path migration = Path.of("src/main/resources/db/migration/V21__seed_hr_permissions_for_roles.sql");
        assertTrue(Files.exists(migration), "V21 migration file must exist");
        String sql = Files.readString(migration);

        List<String> expectedFeatures = List.of(
                "HR", "HR_ORG", "EMPLOYEES", "ATTENDANCE", "FACE_BIOMETRIC",
                "LEAVE", "HOLIDAYS", "PAYROLL", "FNF_SETTLEMENTS", "PAYSLIPS",
                "ESS", "WORKFORCE", "HR_REPORTS", "HR_AUDIT_LOGS"
        );
        for (String code : expectedFeatures) {
            assertTrue(sql.contains("'" + code + "'"), "Missing HR feature in V21 SQL: " + code);
        }
        assertTrue(sql.contains("ON CONFLICT (role_id, feature_permission_id) DO NOTHING"));
        assertTrue(sql.contains("ON CONFLICT (system_role_template_id, permission_id) DO NOTHING"));
    }

    @Test
    @DisplayName("SyncPermissionsRequest accepts all CRM, HR, and ERP actions and rejects unknown actions")
    void testSyncPermissionsRequestValidation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        List<String> validActions = List.of(
                "READ", "CREATE", "UPDATE", "WRITE", "DELETE", "APPROVE", "REJECT",
                "RETURN", "DELEGATE", "CANCEL", "ACTIVATE", "DEACTIVATE", "EXPORT",
                "MANAGE", "SUBMIT_APPROVAL", "SUBMIT", "POST", "REVERSE", "COMPLETE",
                "CONSUME", "RESERVE", "RELEASE", "ASSIGN", "MERGE", "CONVERT", "IMPORT",
                "ONBOARD", "CLOSE", "CONVERT_ORDER", "SEND", "EXECUTE"
        );

        for (String action : validActions) {
            assertTrue(PermissionAction.isValid(action), "PermissionAction must support: " + action);
            SyncPermissionsRequest req = SyncPermissionsRequest.builder()
                    .permissions(List.of(SyncPermissionsRequest.PermissionSyncItem.builder()
                            .featureCode("CRM")
                            .action(action)
                            .enabled(true)
                            .build()))
                    .build();
            assertTrue(validator.validate(req).isEmpty(), "Expected no validation errors for action: " + action);
        }

        SyncPermissionsRequest invalidReq = SyncPermissionsRequest.builder()
                .permissions(List.of(SyncPermissionsRequest.PermissionSyncItem.builder()
                        .featureCode("CRM")
                        .action("INVALID_ACTION")
                        .enabled(true)
                        .build()))
                .build();
        assertFalse(validator.validate(invalidReq).isEmpty(), "Expected validation failure for INVALID_ACTION");
    }
}
