package com.mark2.hrms.config.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HrmsAuthorizationManagerTest {

    private HrmsAuthorizationManager authorizationManager;

    @BeforeEach
    void setUp() {
        SsoAuthorizationProperties props = new SsoAuthorizationProperties();
        props.setModules(Map.of(
                "PAYROLL", List.of("/api/hr/payroll-runs", "/api/hr/payroll-runs/**"),
                "ATTENDANCE", List.of("/api/hr/attendance-records", "/api/hr/attendance-records/**")
        ));
        authorizationManager = new HrmsAuthorizationManager(props, new FeatureGroupPermissionResolver(props));
    }

    @Test
    void payrollCalculate_requiresPayrollUpdate_andGrantsWhenAuthorized() {
        UUID runId = UUID.randomUUID();
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/hr/payroll-runs/" + runId + "/calculate");

        var grantedAuth = new UsernamePasswordAuthenticationToken(
                "hr-user", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_PAYROLL_ACTION_UPDATE")));
        var deniedAuth = new UsernamePasswordAuthenticationToken(
                "viewer", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_PAYROLL_ACTION_READ")));

        AuthorizationDecision allowed = authorizationManager.authorize(() -> grantedAuth, new RequestAuthorizationContext(req));
        AuthorizationDecision denied = authorizationManager.authorize(() -> deniedAuth, new RequestAuthorizationContext(req));

        assertThat(allowed.isGranted()).isTrue();
        assertThat(denied.isGranted()).isFalse();
    }

    @Test
    void payrollFinalize_requiresPayrollApprove_andGrantsWhenAuthorized() {
        UUID runId = UUID.randomUUID();
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/hr/payroll-runs/" + runId + "/finalize");

        var grantedAuth = new UsernamePasswordAuthenticationToken(
                "hr-approver", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_PAYROLL_ACTION_APPROVE")));
        var deniedAuth = new UsernamePasswordAuthenticationToken(
                "hr-editor", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_PAYROLL_ACTION_UPDATE")));

        AuthorizationDecision allowed = authorizationManager.authorize(() -> grantedAuth, new RequestAuthorizationContext(req));
        AuthorizationDecision denied = authorizationManager.authorize(() -> deniedAuth, new RequestAuthorizationContext(req));

        assertThat(allowed.isGranted()).isTrue();
        assertThat(denied.isGranted()).isFalse();
    }

    @Test
    void attendanceRollup_requiresAttendanceUpdate_andGrantsWhenAuthorized() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/hr/attendance-records/rollup");

        var grantedAuth = new UsernamePasswordAuthenticationToken(
                "att-user", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_ATTENDANCE_ACTION_UPDATE")));
        var deniedAuth = new UsernamePasswordAuthenticationToken(
                "viewer", "n/a", List.of(new SimpleGrantedAuthority("FEATURE_ATTENDANCE_ACTION_READ")));

        AuthorizationDecision allowed = authorizationManager.authorize(() -> grantedAuth, new RequestAuthorizationContext(req));
        AuthorizationDecision denied = authorizationManager.authorize(() -> deniedAuth, new RequestAuthorizationContext(req));

        assertThat(allowed.isGranted()).isTrue();
        assertThat(denied.isGranted()).isFalse();
    }
}
