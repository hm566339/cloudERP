package com.erp.account.integration.workflow;

import com.erp.account.common.dto.request.ApiRequest;
import com.erp.account.integration.workflow.client.ErpDomainEventHelper;
import com.erp.account.integration.workflow.client.WorkflowClient;
import com.erp.account.integration.workflow.client.WorkflowClientImpl;
import com.erp.account.integration.workflow.client.WorkflowServiceClient;
import com.erp.account.modules.vendor.entity.Vendor;
import com.erp.account.security.AuthenticationFilter;
import com.erp.account.security.CurrentUserContext;
import com.erp.account.security.authorization.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ErpDomainEventMultiTenantTest {

    private final UUID companyA = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private final UUID companyB = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("WorkflowClientImpl forwards X-Company-Id and X-Service-Token on publishDomainEvent")
    void testWorkflowClientSendsCompanyAndServiceToken() {
        List<Object[]> calls = new ArrayList<>();
        WorkflowServiceClient feignClient = (WorkflowServiceClient) Proxy.newProxyInstance(
                WorkflowServiceClient.class.getClassLoader(),
                new Class<?>[]{WorkflowServiceClient.class},
                (proxy, method, args) -> {
                    if ("publishDomainEvent".equals(method.getName())) {
                        calls.add(args);
                    }
                    return null;
                }
        );

        WorkflowClientImpl client = new WorkflowClientImpl(feignClient);
        client.setInternalServiceToken("test-internal-token-123");

        UUID docId = UUID.randomUUID();
        client.publishDomainEvent(
                companyA,
                "purchase_order.created",
                "PURCHASE_ORDER",
                docId,
                "PO-001",
                Map.of("amount", 75000)
        );

        assertEquals(1, calls.size());
        Object[] callArgs = calls.get(0);
        assertEquals(companyA, callArgs[0]);
        assertEquals("test-internal-token-123", callArgs[1]);

        @SuppressWarnings("unchecked")
        ApiRequest<Map<String, Object>> req = (ApiRequest<Map<String, Object>>) callArgs[2];
        Map<String, Object> body = req.getData();
        assertEquals("purchase_order.created", body.get("eventName"));
        assertEquals("PURCHASE_ORDER", body.get("documentType"));
        assertEquals(docId.toString(), body.get("documentId"));
        assertEquals("PO-001", body.get("documentNumber"));
    }

    @Test
    @DisplayName("ErpDomainEventHelper normalizes Purchase and Expense payloads isolated per companyId")
    void testPurchaseAndExpenseNormalizedPayloadsPerCompany() {
        List<Object[]> published = new ArrayList<>();
        WorkflowClient workflowClient = (WorkflowClient) Proxy.newProxyInstance(
                WorkflowClient.class.getClassLoader(),
                new Class<?>[]{WorkflowClient.class},
                (proxy, method, args) -> {
                    if ("publishDomainEvent".equals(method.getName())) {
                        published.add(args);
                    }
                    return null;
                }
        );

        UUID poId = UUID.randomUUID();
        UUID vendorId = UUID.randomUUID();
        Vendor vendor = new Vendor();
        vendor.setId(vendorId);
        vendor.setVendorName("Acme Industrial Supply");
        vendor.setEmail("orders@acme.example");

        ErpDomainEventHelper.publishPurchaseEvent(
                workflowClient,
                companyA,
                "purchase_order.created",
                "PURCHASE_ORDER",
                poId,
                "PO-A-009",
                vendor,
                null,
                new BigDecimal("65000.00"),
                "INR",
                LocalDate.of(2026, 12, 1),
                "DRAFT",
                Map.of("customFlag", true)
        );

        assertEquals(1, published.size());
        assertEquals(companyA, published.get(0)[0]);
        assertEquals("purchase_order.created", published.get(0)[1]);
        assertEquals("PURCHASE_ORDER", published.get(0)[2]);
        assertEquals(poId, published.get(0)[3]);
        assertEquals("PO-A-009", published.get(0)[4]);

        @SuppressWarnings("unchecked")
        Map<String, Object> poPayload = (Map<String, Object>) published.get(0)[5];
        assertEquals("PURCHASE", poPayload.get("module"));
        assertEquals(new BigDecimal("65000.00"), poPayload.get("amount"));
        assertEquals(new BigDecimal("65000.00"), poPayload.get("totalAmount"));
        assertEquals("PO-A-009", poPayload.get("documentNumber"));
        assertEquals("Acme Industrial Supply", poPayload.get("vendorName"));
        assertEquals("orders@acme.example", poPayload.get("vendorEmail"));

        UUID expId = UUID.randomUUID();
        UUID requesterId = UUID.randomUUID();
        ErpDomainEventHelper.publishExpenseEvent(
                workflowClient,
                companyB,
                "expense_request.submitted",
                "EXPENSE_REQUEST",
                expId,
                "EXP-B-042",
                requesterId,
                new BigDecimal("14500.50"),
                "INR",
                LocalDate.of(2026, 12, 1),
                "SUBMITTED",
                null
        );

        assertEquals(2, published.size());
        assertEquals(companyB, published.get(1)[0]);
        assertEquals("expense_request.submitted", published.get(1)[1]);
        assertEquals("EXPENSE_REQUEST", published.get(1)[2]);
        assertEquals(expId, published.get(1)[3]);
        assertEquals("EXP-B-042", published.get(1)[4]);

        @SuppressWarnings("unchecked")
        Map<String, Object> expPayload = (Map<String, Object>) published.get(1)[5];
        assertEquals("EXPENSES", expPayload.get("module"));
        assertEquals(new BigDecimal("14500.50"), expPayload.get("amount"));
        assertEquals(new BigDecimal("14500.50"), expPayload.get("totalAmount"));
        assertEquals("EXP-B-042", expPayload.get("documentNumber"));
        assertEquals(requesterId.toString(), expPayload.get("requesterId"));
        assertEquals("SUBMITTED", expPayload.get("status"));
    }

    @Test
    @DisplayName("AuthenticationFilter accepts valid X-Service-Token scoped to X-Company-Id and leaves invalid or unscoped calls unauthenticated")
    void testAuthenticationFilterServiceTokenTenantScoping() throws Exception {
        AuthenticationFilter filter = new AuthenticationFilter(null, null);
        ReflectionTestUtils.setField(filter, "internalServiceToken", "svc-secret-xyz");

        // 1. Valid token + X-Company-Id authenticates scoped to companyB
        MockHttpServletRequest validReq = new MockHttpServletRequest("POST", "/api/v1/sales-invoices");
        validReq.addHeader("X-Service-Token", "svc-secret-xyz");
        validReq.addHeader("X-Company-Id", companyB.toString());
        MockHttpServletResponse validRes = new MockHttpServletResponse();
        AtomicInteger validChainCount = new AtomicInteger();
        FilterChain validChain = (ServletRequest req, ServletResponse res) -> validChainCount.incrementAndGet();

        filter.doFilter(validReq, validRes, validChain);
        assertEquals(1, validChainCount.get());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth, "Valid X-Service-Token with X-Company-Id should populate SecurityContext");
        assertTrue(auth.getPrincipal() instanceof AuthenticatedUser);
        AuthenticatedUser principal = (AuthenticatedUser) auth.getPrincipal();
        assertEquals(companyB, principal.getOrganizationId());
        assertEquals(companyB, CurrentUserContext.getCompanyId());
        assertTrue(principal.hasPermission("PURCHASE_ORDERS", "WRITE"));
        assertTrue(principal.hasPermission("EXPENSE_REQUESTS", "WRITE"));

        // 2. Wrong token -> leaves SecurityContext unauthenticated (fail-closed)
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
        MockHttpServletRequest badTokenReq = new MockHttpServletRequest("POST", "/api/v1/sales-invoices");
        badTokenReq.addHeader("X-Service-Token", "wrong-token");
        badTokenReq.addHeader("X-Company-Id", companyB.toString());
        MockHttpServletResponse badTokenRes = new MockHttpServletResponse();
        AtomicInteger badChainCount = new AtomicInteger();
        FilterChain badChain = (ServletRequest req, ServletResponse res) -> badChainCount.incrementAndGet();

        filter.doFilter(badTokenReq, badTokenRes, badChain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(CurrentUserContext.getCompanyId());
        assertEquals(1, badChainCount.get());

        // 3. Valid token WITHOUT X-Company-Id -> leaves SecurityContext unauthenticated (no cross-tenant wildcard)
        SecurityContextHolder.clearContext();
        CurrentUserContext.clear();
        MockHttpServletRequest noCompanyReq = new MockHttpServletRequest("POST", "/api/v1/sales-invoices");
        noCompanyReq.addHeader("X-Service-Token", "svc-secret-xyz");
        MockHttpServletResponse noCompanyRes = new MockHttpServletResponse();
        AtomicInteger noCompanyChainCount = new AtomicInteger();
        FilterChain noCompanyChain = (ServletRequest req, ServletResponse res) -> noCompanyChainCount.incrementAndGet();

        filter.doFilter(noCompanyReq, noCompanyRes, noCompanyChain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(CurrentUserContext.getCompanyId());
        assertEquals(1, noCompanyChainCount.get());
    }
}
