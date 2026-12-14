package com.mark2.hrms.config.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HrmsAuthorizationManagerAccountantTest {

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void accountantWithNestedCompanyModulePermissionsIsAuthorizedForEssPayslipsAndPayrollRead() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        SsoTokenVerifyResponse verify = SsoTokenVerifyResponse.builder()
                .valid(true)
                .user(SsoTokenVerifyResponse.SsoUser.builder()
                        .id(userId)
                        .username("accountant@company.com")
                        .accountStatus("ACTIVE")
                        .build())
                .organization(SsoTokenVerifyResponse.SsoOrganization.builder()
                        .id(UUID.randomUUID())
                        .accessMode("FULL")
                        .build())
                .currentCompany(SsoTokenVerifyResponse.SsoCompany.builder()
                        .id(companyId)
                        .code("KASERA")
                        .active(true)
                        .membership(SsoTokenVerifyResponse.SsoMembership.builder()
                                .status("ACTIVE")
                                .role(SsoTokenVerifyResponse.SsoRole.builder().name("ACCOUNTANT").status(true).build())
                                .build())
                        .modules(List.of(
                                SsoTokenVerifyResponse.SsoModule.builder()
                                        .name("HR")
                                        .active(true)
                                        .features(List.of(
                                                feature("PAYROLL", "READ"),
                                                feature("PAYSLIPS", "READ"),
                                                feature("HR_REPORTS", "READ"),
                                                feature("LEAVE", "READ"),
                                                feature("LEAVE", "CREATE"),
                                                feature("ESS", "READ")
                                        ))
                                        .build()
                        ))
                        .build())
                .build();

        AuthenticatedUser principal = AuthenticatedUser.from(verify);
        List<GrantedAuthority> authorities = SsoAuthorities.from(verify);
        var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);

        SsoAuthorizationProperties props = new SsoAuthorizationProperties();
        props.setModules(Map.of(
                "PAYROLL", List.of("/api/hr/payroll-runs", "/api/hr/payroll-runs/**"),
                "PAYSLIPS", List.of("/api/hr/payslips", "/api/hr/payslips/**"),
                "HR_REPORTS", List.of("/api/hr/reports", "/api/hr/reports/**"),
                "LEAVE", List.of("/api/hr/leave-applications", "/api/hr/leave-applications/**"),
                "ESS", List.of("/api/hr/requests", "/api/hr/requests/**")
        ));
        HrmsAuthorizationManager manager = new HrmsAuthorizationManager(props, new FeatureGroupPermissionResolver(props));

        assertThat(principal.getCompanyId()).isEqualTo(companyId);
        assertThat(principal.hasActiveRole("ACCOUNTANT")).isTrue();
        assertThat(authorize(manager, auth, "GET", "/api/hr/payroll-runs")).isTrue();
        assertThat(authorize(manager, auth, "GET", "/api/hr/payslips")).isTrue();
        assertThat(authorize(manager, auth, "GET", "/api/hr/reports/payroll-register")).isTrue();
        assertThat(authorize(manager, auth, "POST", "/api/hr/leave-applications")).isTrue();
        assertThat(authorize(manager, auth, "POST", "/api/hr/payroll-runs/" + UUID.randomUUID() + "/finalize")).isFalse();
    }

    private boolean authorize(HrmsAuthorizationManager manager, UsernamePasswordAuthenticationToken auth,
                              String method, String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        return manager.authorize(() -> auth, new RequestAuthorizationContext(req)).isGranted();
    }

    private SsoTokenVerifyResponse.SsoFeature feature(String code, String action) {
        return SsoTokenVerifyResponse.SsoFeature.builder()
                .featureCode(code)
                .permissions(List.of(SsoTokenVerifyResponse.SsoPermission.builder()
                        .moduleName("HR")
                        .featureCode(code)
                        .action(action)
                        .permissionCode(code + ":" + action)
                        .active(true)
                        .allowed(true)
                        .build()))
                .build();
    }
}
