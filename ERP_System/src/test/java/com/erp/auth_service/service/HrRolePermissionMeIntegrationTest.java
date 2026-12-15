package com.erp.auth_service.service;

import com.erp.auth_service.dto.request.SyncPermissionsRequest;
import com.erp.auth_service.dto.response.EffectivePermissionsResponse;
import com.erp.auth_service.dto.response.SsoMeResponse;
import com.erp.auth_service.dto.response.UserFeatureDto;
import com.erp.auth_service.dto.response.UserPermissionDetailDto;
import com.erp.auth_service.model.*;
import com.erp.auth_service.model.Module;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.security.JwtDecoder;
import com.erp.auth_service.service.impl.PermissionServiceImpl;
import com.erp.auth_service.service.impl.UserServiceImpl;
import com.erp.auth_service.utility.AccountStatus;
import com.erp.auth_service.utility.PermissionAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HrRolePermissionMeIntegrationTest {

    @Mock private UserRepository userRepository;
    @Mock private SessionRepository sessionRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private CompanyModuleRepository companyModuleRepository;
    @Mock private UserPortalAccessRepository userPortalAccessRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RolePermissionRepository rolePermissionRepository;
    @Mock private FeaturePermissionRepository featurePermissionRepository;
    @Mock private UserPermissionRepository userPermissionRepository;
    @Mock private PermissionService permissionService;
    @Mock private JwtDecoder jwtDecoder;

    @InjectMocks
    private UserServiceImpl userService;

    @InjectMocks
    private PermissionServiceImpl permService;

    @Test
    @DisplayName("PermissionAction supports HR actions MANAGE, SUBMIT_APPROVAL, POST, and REVERSE")
    void testPermissionActionSupportsHrActions() {
        assertTrue(PermissionAction.isValid("MANAGE"));
        assertTrue(PermissionAction.isValid("SUBMIT_APPROVAL"));
        assertTrue(PermissionAction.isValid("POST"));
        assertTrue(PermissionAction.isValid("REVERSE"));
    }

    @Test
    @DisplayName("syncRolePermissions persists HR actions without rejecting MANAGE or SUBMIT_APPROVAL")
    void testSyncRolePermissionsAcceptsHrActions() {
        UUID roleId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Company company = Company.builder().id(UUID.randomUUID()).companyCode("KASERA").build();
        Role role = Role.builder().id(roleId).name("Accountant").company(company).status(true).build();

        Feature hrFeature = Feature.builder().id(UUID.randomUUID()).code("HR").name("HR & Payroll Module").moduleName("HR").active(true).build();
        FeaturePermission fpManage = FeaturePermission.builder().id(UUID.randomUUID()).feature(hrFeature).action("MANAGE").permissionCode("HR:MANAGE").active(true).build();

        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(featurePermissionRepository.findByFeature_CodeIgnoreCaseAndActionIgnoreCase("HR", "MANAGE"))
                .thenReturn(Optional.of(fpManage));
        when(rolePermissionRepository.findById(any())).thenReturn(Optional.empty());
        when(rolePermissionRepository.findByRole_Id(roleId)).thenReturn(List.of(RolePermission.builder().role(role).permission(fpManage).build()));

        SyncPermissionsRequest req = new SyncPermissionsRequest();
        SyncPermissionsRequest.PermissionSyncItem item = new SyncPermissionsRequest.PermissionSyncItem();
        item.setFeatureCode("HR");
        item.setAction("MANAGE");
        item.setEnabled(true);
        req.setPermissions(List.of(item));

        var synced = permService.syncRolePermissions(adminId, roleId, req);
        assertEquals(1, synced.size());
        assertEquals("HR:MANAGE", synced.get(0).getPermissionCode());
        verify(rolePermissionRepository).save(any(RolePermission.class));
    }

    @Test
    @DisplayName("/api/sso/me populates HR module features when Accountant role has HR permissions")
    void testGetSsoMePopulatesHrFeatures() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID hrModuleId = UUID.randomUUID();
        String token = "valid-token";

        Organization org = Organization.builder().id(UUID.randomUUID()).organizationCode("kasera").displayName("kasera").build();
        Company company = Company.builder().id(companyId).companyCode("KASERA").companyName("kasera").organization(org).active(true).build();
        Module hrModule = Module.builder().id(hrModuleId).name("HR").host("hrms-service.local").moduleStatus(true).build();
        CompanyModule hrCompMod = CompanyModule.builder().id(UUID.randomUUID()).company(company).module(hrModule).active(true).build();

        Role accountantRole = Role.builder().id(UUID.randomUUID()).name("Accountant").company(company).status(true).build();
        User user = User.builder()
                .id(userId)
                .username("harshomohit3@gmail.com")
                .email("harshomohit3@gmail.com")
                .accountStatus(AccountStatus.ACTIVE)
                .userRoles(List.of(UserRole.builder().role(accountantRole).build()))
                .build();

        Session session = Session.builder()
                .accessToken(token)
                .accessTokenValidTill(LocalDateTime.now().plusHours(1))
                .organization(org)
                .company(company)
                .build();

        when(jwtDecoder.isTokenValid(token)).thenReturn(true);
        when(jwtDecoder.extractUserId(token)).thenReturn(userId);
        when(sessionRepository.findByAccessToken(token)).thenReturn(Optional.of(session));
        when(userRepository.findByIdWithRolesAndPortalAccess(userId)).thenReturn(Optional.of(user));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(companyModuleRepository.findByCompany_IdAndActiveTrue(companyId)).thenReturn(List.of(hrCompMod));
        when(userPortalAccessRepository.findAllByUser_Id(userId)).thenReturn(Collections.emptyList());

        EffectivePermissionsResponse effective = EffectivePermissionsResponse.builder()
                .userId(userId)
                .roles(List.of("Accountant"))
                .features(List.of(
                        UserFeatureDto.builder().featureCode("PAYROLL").featureName("Payroll & Statutory").moduleName("HR").source("ROLE").build(),
                        UserFeatureDto.builder().featureCode("PAYSLIPS").featureName("Payslips").moduleName("HR").source("ROLE").build()))
                .permissions(List.of(
                        UserPermissionDetailDto.builder().featureCode("PAYROLL").action("READ").permissionCode("PAYROLL:READ").moduleName("HR").source("ROLE").active(true).allowed(true).build(),
                        UserPermissionDetailDto.builder().featureCode("PAYSLIPS").action("READ").permissionCode("PAYSLIPS:READ").moduleName("HR").source("ROLE").active(true).allowed(true).build()))
                .build();
        when(permissionService.getEffectivePermissions(userId, companyId)).thenReturn(effective);

        SsoMeResponse response = userService.getSsoMe(token, companyId);

        assertNotNull(response);
        SsoMeResponse.ModuleContext hrCtx = response.getModules().stream()
                .filter(m -> "hr".equalsIgnoreCase(m.getCode()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, hrCtx.getFeatures().size());
    }
}
