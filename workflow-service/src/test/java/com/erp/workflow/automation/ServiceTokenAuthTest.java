package com.erp.workflow.automation;

import com.erp.workflow.security.AuthenticationFilter;
import com.erp.workflow.security.CurrentUserContext;
import com.erp.workflow.security.SecurityUtils;
import com.erp.workflow.security.sso.SsoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ServiceTokenAuthTest {

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
    }

    @Test
    void authenticatesInternalServiceWithValidServiceTokenAndCompanyId() throws Exception {
        SsoService sso = (SsoService) Proxy.newProxyInstance(
                SsoService.class.getClassLoader(), new Class<?>[]{SsoService.class}, (p, m, a) -> null);
        AuthenticationFilter filter = new AuthenticationFilter(sso);
        ReflectionTestUtils.setField(filter, "internalServiceToken", "test-internal-secret");

        UUID companyA = UUID.fromString("11111111-1111-1111-1111-111111111111");
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/workflow/automation/events/publish");
        req.addHeader("X-Service-Token", "test-internal-secret");
        req.addHeader("X-Company-Id", companyA.toString());
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (request, response) -> {
            assertNotNull(SecurityContextHolder.getContext().getAuthentication());
            assertTrue(SecurityContextHolder.getContext().getAuthentication().isAuthenticated());
            assertEquals(companyA, SecurityUtils.getCurrentCompanyId().orElse(null));
        });
    }

    @Test
    void rejectsInvalidServiceTokenWithoutAuthenticating() throws Exception {
        SsoService sso = (SsoService) Proxy.newProxyInstance(
                SsoService.class.getClassLoader(), new Class<?>[]{SsoService.class}, (p, m, a) -> null);
        AuthenticationFilter filter = new AuthenticationFilter(sso);
        ReflectionTestUtils.setField(filter, "internalServiceToken", "test-internal-secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/workflow/automation/events/publish");
        req.addHeader("X-Service-Token", "wrong-secret");
        req.addHeader("X-Company-Id", UUID.randomUUID().toString());
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
