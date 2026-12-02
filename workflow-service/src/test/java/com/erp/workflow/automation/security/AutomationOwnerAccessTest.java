package com.erp.workflow.automation.security;

import com.erp.workflow.automation.controller.AutomationWorkflowController;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.service.AutomationWorkflowService;
import com.erp.workflow.common.dto.ApiResponse;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.security.CurrentUserContext;
import com.erp.workflow.security.authorization.AuthenticatedUser;
import com.erp.workflow.security.authorization.SsoAuthorities;
import com.erp.workflow.security.authorization.SsoAuthorizationManager;
import com.erp.workflow.security.authorization.SsoAuthorizationProperties;
import com.erp.workflow.security.dto.sso.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AutomationOwnerAccessTest {

    private final UUID kaseraCompanyId = UUID.fromString("f29bed4e-9fa0-49c2-8921-a525834e99e9");
    private final UUID otherCompanyId = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private SsoAuthorizationManager ssoAuthorizationManager;
    private AutomationSecurityService automationSecurityService;
    private AutomationWorkflowController controller;

    @BeforeEach
    void setUp() {
        SsoAuthorizationProperties props = new SsoAuthorizationProperties();
        props.setModules(Map.of(
                "WORKFLOW_DEFINITIONS", List.of(
                        "/api/v1/workflow/definitions",
                        "/api/v1/workflow/definitions/**",
                        "/api/v1/workflow/automation",
                        "/api/v1/workflow/automation/**"
                )
        ));
        props.setFeatureGroups(Map.of(
                "WORKFLOW", Map.of(
                        "WORKFLOW_DEFINITIONS", List.of("READ", "CREATE", "UPDATE", "WRITE", "DELETE", "ACTIVATE", "DEACTIVATE", "CANCEL", "EXPORT")
                )
        ));
        ssoAuthorizationManager = new SsoAuthorizationManager(props);
        automationSecurityService = new AutomationSecurityService(null, new ObjectMapper());

        AutomationWorkflowService wfServiceProxy = (AutomationWorkflowService) Proxy.newProxyInstance(
                AutomationWorkflowService.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowService.class},
                (proxy, method, args) -> {
                    if ("listWorkflows".equals(method.getName())) {
                        UUID companyId = (UUID) args[0];
                        automationSecurityService.checkCanRead(companyId);
                        return new PageImpl<>(List.of(
                                AutomationWorkflowResponse.builder()
                                        .id(UUID.randomUUID())
                                        .companyId(companyId)
                                        .name("Kasera Quotation Flow")
                                        .build()
                        ));
                    }
                    return null;
                }
        );

        controller = new AutomationWorkflowController(wfServiceProxy);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
    }

    private TokenVerifyResponse buildOwnerVerifyResponse(UUID companyId, boolean includeExplicitPerm) {
        List<PermissionResponse> perms = includeExplicitPerm
                ? List.of(PermissionResponse.builder()
                        .moduleName("WORKFLOW")
                        .featureCode("WORKFLOW_DEFINITIONS")
                        .permissionCode("WORKFLOW_DEFINITIONS:READ")
                        .action("READ")
                        .active(true)
                        .allowed(true)
                        .build())
                : List.of();

        return TokenVerifyResponse.builder()
                .valid(true)
                .user(UserResponse.builder()
                        .id(UUID.randomUUID())
                        .username("kasera-owner")
                        .companyId(companyId)
                        .organizationId(companyId)
                        .accountStatus(AccountStatus.ACTIVE)
                        .accessMode("FULL")
                        .role(List.of(RoleResponse.builder().name("OWNER").status(true).build()))
                        .features(List.of(FeatureResponse.builder().featureCode("WORKFLOW").build()))
                        .permissions(perms)
                        .build())
                .membership(MembershipResponse.builder().memberType("OWNER").build())
                .build();
    }

    @Test
    @DisplayName("Company OWNER with matching X-Company-Id gets 200 OK on GET /api/v1/workflow/automation/workflows")
    void testOwnerAllowedForOwnCompanyAutomationWorkflows() throws Exception {
        TokenVerifyResponse verifyResponse = buildOwnerVerifyResponse(kaseraCompanyId, true);
        AuthenticatedUser principal = AuthenticatedUser.from(verifyResponse);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, SsoAuthorities.from(verifyResponse)
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        CurrentUserContext.setCompanyId(kaseraCompanyId);
        CurrentUserContext.setUserId(principal.getUserId());
        CurrentUserContext.setUsername(principal.getUsername());
        CurrentUserContext.setUserRole("OWNER");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/workflow/automation/workflows");
        req.addHeader("X-Company-Id", kaseraCompanyId.toString());
        AuthorizationDecision decision = ssoAuthorizationManager.authorize(() -> auth, new RequestAuthorizationContext(req));
        assertNotNull(decision);
        assertTrue(decision.isGranted(), "OWNER must be granted access to GET /api/v1/workflow/automation/workflows for own company");

        automationSecurityService.checkCanRead(kaseraCompanyId);
        automationSecurityService.checkCanWrite(kaseraCompanyId);
        automationSecurityService.checkCanPublish(kaseraCompanyId);
        automationSecurityService.checkCanExecute(kaseraCompanyId);

        ResponseEntity<ApiResponse<Page<AutomationWorkflowResponse>>> res =
                controller.listWorkflows(null, null, kaseraCompanyId, PageRequest.of(0, 20));
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertNotNull(res.getBody());
        assertTrue(res.getBody().isSuccess());
        assertEquals(1, res.getBody().getData().getTotalElements());
        assertEquals(kaseraCompanyId, res.getBody().getData().getContent().get(0).getCompanyId());
    }

    @Test
    @DisplayName("Company OWNER attempting to access another company's X-Company-Id is denied (403 Forbidden)")
    void testOwnerDeniedForCrossTenantCompanyId() {
        TokenVerifyResponse verifyResponse = buildOwnerVerifyResponse(kaseraCompanyId, true);
        AuthenticatedUser principal = AuthenticatedUser.from(verifyResponse);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, SsoAuthorities.from(verifyResponse)
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        CurrentUserContext.setCompanyId(kaseraCompanyId);

        MockHttpServletRequest crossTenantReq = new MockHttpServletRequest("GET", "/api/v1/workflow/automation/workflows");
        crossTenantReq.addHeader("X-Company-Id", otherCompanyId.toString());
        AuthorizationDecision decision = ssoAuthorizationManager.authorize(() -> auth, new RequestAuthorizationContext(crossTenantReq));
        assertNotNull(decision);
        assertFalse(decision.isGranted(), "OWNER must NOT access another company's X-Company-Id");

        assertThrows(AccessDeniedException.class, () -> automationSecurityService.checkCanRead(otherCompanyId));
        assertThrows(UnauthorizedWorkflowActionException.class,
                () -> controller.listWorkflows(null, null, otherCompanyId, PageRequest.of(0, 20)));
    }
}
