package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.security.SsrfSafeHttpClient;
import com.erp.workflow.dto.request.SubmitWorkflowRequest;
import com.erp.workflow.dto.response.WorkflowTransactionResponse;
import com.erp.workflow.integration.communication.CommunicationServiceClient;
import com.erp.workflow.service.WorkflowExecutionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class HttpRequestAndErpNodeHandlersTest {

    private static class StubSsrfSafeHttpClient extends SsrfSafeHttpClient {
        private SsrfHttpResponse stubResponse;

        public StubSsrfSafeHttpClient() {
            super(null);
        }

        public void setResponse(SsrfHttpResponse response) {
            this.stubResponse = response;
        }

        @Override
        public SsrfHttpResponse execute(SsrfHttpRequest request) throws IOException {
            return stubResponse;
        }
    }

    private StubSsrfSafeHttpClient httpClient;
    private RestrictedExpressionEvaluator expressionEvaluator;
    private ObjectMapper objectMapper;

    private HttpRequestNodeHandler httpHandler;
    private ErpActionNodeHandler erpHandler;
    private AccountInvoiceActionNodeHandler invoiceHandler;
    private AutomationNodeRegistry nodeRegistry;

    private UUID companyId;
    private UUID executionId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        executionId = UUID.randomUUID();

        httpClient = new StubSsrfSafeHttpClient();
        expressionEvaluator = new RestrictedExpressionEvaluator();
        objectMapper = new ObjectMapper();

        httpHandler = new HttpRequestNodeHandler(httpClient, expressionEvaluator, objectMapper);
        erpHandler = new ErpActionNodeHandler(expressionEvaluator);
        invoiceHandler = new AccountInvoiceActionNodeHandler(expressionEvaluator, objectMapper);

        nodeRegistry = new AutomationNodeRegistry(List.of(
                new TriggerNodeHandler(),
                new IfConditionHandler(expressionEvaluator),
                new SetTransformHandler(expressionEvaluator),
                new DelayNodeHandler(),
                httpHandler,
                erpHandler,
                invoiceHandler));
    }

    @Test
    @DisplayName("Should execute HttpRequestNodeHandler with token interpolation and return success output")
    void testHttpRequestNodeExecution() throws IOException {
        SsrfSafeHttpClient.SsrfHttpResponse mockResp = SsrfSafeHttpClient.SsrfHttpResponse.builder()
                .statusCode(200)
                .statusMessage("OK")
                .body("{\"orderProcessed\": true, \"id\": \"ORD-999\"}")
                .headers(Map.of("Content-Type", List.of("application/json")))
                .build();

        httpClient.setResponse(mockResp);

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of("orderId", "ORD-12345", "amount", 1500));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_http")
                .nodeType("connector:http")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("url", "https://api.external.com/orders/{{ $trigger.orderId }}");
        config.put("method", "POST");
        config.put("body", "{\"amount\": \"{{ $trigger.amount }}\"}");

        NodeExecutionOutput output = httpHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals(200, output.getOutputData().get("statusCode"));
        assertEquals(true, output.getOutputData().get("success"));
        assertNotNull(output.getOutputData().get("data"));
    }

    @Test
    @DisplayName("Should execute ErpActionNodeHandler for CRM lead creation and interpolate fields")
    void testErpActionCrmLeadExecution() {
        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of("customerName", "Acme Enterprise Corp", "customerEmail", "contact@acme.com"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_crm")
                .nodeType("erp:crm:lead")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("leadName", "{{ $trigger.customerName }}");
        config.put("email", "{{ $trigger.customerEmail }}");
        config.put("source", "AUTOMATION_STUDIO");

        NodeExecutionOutput output = erpHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals("Acme Enterprise Corp", output.getOutputData().get("leadName"));
        assertEquals("contact@acme.com", output.getOutputData().get("email"));
        assertEquals("AUTOMATION_STUDIO", output.getOutputData().get("source"));
        assertEquals("NEW", output.getOutputData().get("status"));
        assertNotNull(output.getOutputData().get("leadId"));
    }

    @Test
    @DisplayName("Should execute ErpActionNodeHandler for Manufacturing production orders")
    void testErpActionManufacturingOrderExecution() {
        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of("sku", "ROBOT-ARM-01"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_mfg")
                .nodeType("erp:manufacturing:order")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("bomId", "BOM-{{ $trigger.sku }}");
        config.put("plannedQuantity", 50);

        NodeExecutionOutput output = erpHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals("BOM-ROBOT-ARM-01", output.getOutputData().get("bomId"));
        assertEquals(50, output.getOutputData().get("plannedQuantity"));
        assertEquals("RELEASED", output.getOutputData().get("status"));
        assertNotNull(output.getOutputData().get("orderNumber"));
    }

    @Test
    @DisplayName("Should resolve HTTP and ERP handlers from AutomationNodeRegistry using fuzzy type resolution")
    void testNodeRegistryResolution() {
        assertTrue(nodeRegistry.isSupported("connector:http"));
        assertTrue(nodeRegistry.isSupported("http_request"));
        assertTrue(nodeRegistry.isSupported("erp:crm:lead"));
        assertTrue(nodeRegistry.isSupported("erp:inventory:stock"));
        assertTrue(nodeRegistry.isSupported("erp:manufacturing:order"));
        assertTrue(nodeRegistry.isSupported("erp:approval:submit"));
        assertTrue(nodeRegistry.isSupported("communication:email"));

        assertTrue(nodeRegistry.getHandler("connector:http").isPresent());
        assertTrue(nodeRegistry.getHandler("erp:crm:lead").isPresent());
        assertTrue(nodeRegistry.getHandler("erp:approval:submit").isPresent());
    }

    @Test
    @DisplayName("Should execute ErpActionNodeHandler for erp:approval:submit with parameter interpolation")
    void testApprovalSubmissionExecution() {
        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "documentId", "11111111-2222-3333-4444-555555555555",
                "documentNumber", "SO-2026-9999",
                "amount", "25000.50"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_approval")
                .nodeType("erp:approval:submit")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("moduleName", "SALES");
        config.put("documentType", "SALES_ORDER");
        config.put("documentId", "{{ $trigger.documentId }}");
        config.put("documentNumber", "{{ $trigger.documentNumber }}");
        config.put("amount", "{{ $trigger.amount }}");
        config.put("comments", "Approval submitted for SO-2026-9999");

        NodeExecutionOutput output = erpHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals("SALES_ORDER", output.getOutputData().get("documentType"));
        assertEquals("SO-2026-9999", output.getOutputData().get("documentNumber"));
        assertNotNull(output.getOutputData().get("transactionId"));
        assertNotNull(output.getOutputData().get("status"));
    }

    @Test
    @DisplayName("Should execute AccountInvoiceActionNodeHandler with expression interpolation and return draft invoice output")
    void testAccountInvoiceActionNodeExecution() {
        UUID customerId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "customerId", customerId.toString(),
                "orderId", orderId.toString(),
                "orderNumber", "SO-2026-4401",
                "amount", "75000.00"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_account_invoice")
                .nodeType("erp:account:invoice:create")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("customerId", "{{ $trigger.customerId }}");
        config.put("invoiceNumber", "INV-{{ $trigger.orderNumber }}");
        config.put("amount", "{{ $trigger.amount }}");
        config.put("currency", "INR");
        config.put("dueDateDays", 45);
        config.put("sourceSalesOrderId", "{{ $trigger.orderId }}");
        config.put("sourceSalesOrderNumber", "{{ $trigger.orderNumber }}");
        config.put("notes", "Auto-generated invoice for order {{ $trigger.orderNumber }}");
        config.put("continueOnError", true);

        NodeExecutionOutput output = invoiceHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        Map<String, Object> data = output.getOutputData();
        assertNotNull(data);
        assertEquals("INV-SO-2026-4401", data.get("invoiceNumber"));
        assertEquals("DRAFT", data.get("status"));
        assertEquals(customerId.toString(), data.get("customerId"));
        assertEquals("INR", data.get("currency"));
        assertEquals(companyId.toString(), data.get("companyId"));
        assertNotNull(data.get("invoiceId"));
        assertNotNull(data.get("invoiceDate"));
        assertNotNull(data.get("dueDate"));
    }

    @Test
    @DisplayName("Should resolve AccountInvoiceActionNodeHandler via AutomationNodeRegistry direct and fuzzy lookup")
    void testAccountInvoiceNodeRegistryLookup() {
        assertTrue(nodeRegistry.getHandler("erp:account:invoice:create").isPresent());
        assertEquals("erp:account:invoice:create",
                nodeRegistry.getHandler("erp:account:invoice:create").get().getNodeType());

        // Fuzzy matches
        assertTrue(nodeRegistry.getHandler("erp:account").isPresent());
        assertTrue(nodeRegistry.getHandler("account:invoice").isPresent());
    }

    @Test
    @DisplayName("Should execute ErpActionNodeHandler fallback with invoice action configuration")
    void testErpActionNodeGenericInvoiceRouting() {
        UUID customerId = UUID.randomUUID();

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "customerId", customerId.toString(),
                "orderNumber", "SO-2026-5502",
                "amount", "45000.00"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_erp_invoice")
                .nodeType("erp:account:invoice:create")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("customerId", "{{ $trigger.customerId }}");
        config.put("invoiceNumber", "INV-{{ $trigger.orderNumber }}");
        config.put("amount", "{{ $trigger.amount }}");
        config.put("currency", "INR");

        NodeExecutionOutput output = erpHandler.execute(ctx, config, Map.of());

        assertNotNull(output);
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        Map<String, Object> data = output.getOutputData();
        assertEquals("INV-SO-2026-5502", data.get("invoiceNumber"));
        assertEquals("DRAFT", data.get("status"));
        assertEquals("INR", data.get("currency"));
        assertNotNull(data.get("invoiceId"));
    }

    @Test
    @DisplayName("Should route connector:email to ErpActionNodeHandler instead of HttpRequestNodeHandler and dispatch email output")
    void testConnectorEmailRoutingAndExecution() {
        var resolvedHandler = nodeRegistry.getHandler("connector:email");
        assertTrue(resolvedHandler.isPresent());
        assertEquals("erp:action", resolvedHandler.get().getNodeType());

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "orderId", "SO-2026-777",
                "customerName", "TechNova Client",
                "customerEmail", "billing@technova.in"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_email")
                .nodeType("connector:email")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("recipient", "{{ $trigger.customerEmail }}");
        config.put("subject", "Order Confirmation #{{ $trigger.orderId }}");
        config.put("content", "Hello {{ $trigger.customerName }}, order {{ $trigger.orderId }} received.");

        NodeExecutionOutput output = resolvedHandler.get().execute(ctx, config, Map.of());

        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals("billing@technova.in", output.getOutputData().get("recipient"));
        assertEquals("Order Confirmation #SO-2026-777", output.getOutputData().get("subject"));
        assertEquals("Hello TechNova Client, order SO-2026-777 received.", output.getOutputData().get("content"));
        assertEquals(true, output.getOutputData().get("dispatched"));
    }

    @Test
    @DisplayName("Should call sales-orders/{id}/generate-invoice with Authorization header and X-Company-Id when sourceSalesOrderId is present")
    void testAccountInvoiceFromSalesOrderRemoteInvocation() {
        UUID orderId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID realInvoiceId = UUID.randomUUID();
        AtomicReference<URI> capturedUri = new AtomicReference<>();
        AtomicReference<HttpMethod> capturedMethod = new AtomicReference<>();
        AtomicReference<HttpHeaders> capturedHeaders = new AtomicReference<>();

        ClientHttpRequestFactory mockFactory = (uri, httpMethod) -> {
            MockClientHttpRequest req = new MockClientHttpRequest(httpMethod, uri);
            capturedUri.set(uri);
            capturedMethod.set(httpMethod);
            byte[] respBytes = ("{\"success\":true,\"data\":{\"id\":\"" + realInvoiceId +
                    "\",\"invoiceNumber\":\"INV-2026-0042\",\"status\":\"DRAFT\",\"totalAmount\":75000.00}}")
                    .getBytes(StandardCharsets.UTF_8);
            MockClientHttpResponse resp = new MockClientHttpResponse(respBytes, HttpStatus.CREATED);
            resp.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            req.setResponse(resp);
            capturedHeaders.set(req.getHeaders());
            return req;
        };

        AccountInvoiceActionNodeHandler remoteHandler = new AccountInvoiceActionNodeHandler(expressionEvaluator,
                objectMapper);
        remoteHandler.setAccountServiceBaseUrl("http://account-service:8081");
        remoteHandler.setAccountServiceAuthToken("svc-jwt-token");
        remoteHandler.setRestClient(RestClient.builder().requestFactory(mockFactory).build());

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "orderId", orderId.toString(),
                "orderNumber", "SO-2026-0042",
                "customerId", customerId.toString(),
                "amount", "75000.00"));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_invoice")
                .nodeType("erp:account:invoice:create")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("customerId", "{{ $trigger.customerId }}");
        config.put("sourceSalesOrderId", "{{ $trigger.orderId }}");
        config.put("sourceSalesOrderNumber", "{{ $trigger.orderNumber }}");
        config.put("amount", "{{ $trigger.amount }}");
        config.put("currency", "INR");

        NodeExecutionOutput output = remoteHandler.execute(ctx, config, Map.of());

        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals(true, output.getOutputData().get("createdRemotely"));
        assertEquals(realInvoiceId.toString(), output.getOutputData().get("invoiceId"));
        assertEquals("INV-2026-0042", output.getOutputData().get("invoiceNumber"));
        assertEquals(HttpMethod.POST, capturedMethod.get());
        assertEquals("/api/account/v1/sales-orders/" + orderId + "/generate-invoice", capturedUri.get().getPath());
        assertEquals("companyId=" + companyId, capturedUri.get().getQuery());
        assertEquals("Bearer svc-jwt-token", capturedHeaders.get().getFirst("Authorization"));
        assertEquals(companyId.toString(), capturedHeaders.get().getFirst("X-Company-Id"));
    }

    @Test
    @DisplayName("Should propagate quotation creator name into approval submission and company chat notification")
    void testErpApprovalSubmitDispatchesChatWithCreatorName() {
        UUID creatorId = UUID.randomUUID();
        UUID quoteId = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();

        AtomicReference<SubmitWorkflowRequest> capturedSubmit = new AtomicReference<>();
        AtomicReference<MockClientHttpRequest> capturedReq = new AtomicReference<>();

        WorkflowExecutionService stubWorkflowService = (WorkflowExecutionService) java.lang.reflect.Proxy.newProxyInstance(
                WorkflowExecutionService.class.getClassLoader(),
                new Class<?>[]{WorkflowExecutionService.class},
                (proxy, method, args) -> {
                    if ("submitWorkflow".equals(method.getName())) {
                        capturedSubmit.set((SubmitWorkflowRequest) args[0]);
                        return WorkflowTransactionResponse.builder()
                                .id(txnId)
                                .companyId(companyId)
                                .documentType("QUOTATION")
                                .documentId(quoteId)
                                .documentNumber("QT-2026-501")
                                .status("PENDING")
                                .currentStageName("Sales Manager Approval")
                                .initiatedBy(creatorId)
                                .initiatedByName("Ananya Verma")
                                .build();
                    }
                    return null;
                }
        );

        ClientHttpRequestFactory mockFactory = (uri, httpMethod) -> {
            MockClientHttpRequest req = new MockClientHttpRequest(httpMethod, uri);
            MockClientHttpResponse resp = new MockClientHttpResponse("{}".getBytes(StandardCharsets.UTF_8), HttpStatus.CREATED);
            resp.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            req.setResponse(resp);
            capturedReq.set(req);
            return req;
        };

        CommunicationServiceClient commClient = new CommunicationServiceClient(RestClient.builder().requestFactory(mockFactory).build());
        commClient.setCommunicationServiceUrl("http://comm-service:8084");
        commClient.setServiceToken("test-token");

        ErpActionNodeHandler approvalHandler = new ErpActionNodeHandler(expressionEvaluator);
        approvalHandler.setWorkflowExecutionService(stubWorkflowService);
        approvalHandler.setCommunicationServiceClient(commClient);

        Map<String, Object> fullCtx = new HashMap<>();
        fullCtx.put("$trigger", Map.of(
                "documentId", quoteId.toString(),
                "documentNumber", "QT-2026-501",
                "amount", "95000",
                "customerName", "Acme Corp",
                "createdByUserId", creatorId.toString(),
                "createdByName", "Ananya Verma"
        ));

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_approve")
                .nodeType("erp:approval:submit")
                .fullContext(fullCtx)
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("moduleName", "SALES");
        config.put("documentType", "QUOTATION");
        config.put("documentId", "{{ $trigger.documentId }}");
        config.put("documentNumber", "{{ $trigger.documentNumber }}");
        config.put("amount", "{{ $trigger.amount }}");
        config.put("approverRole", "SALES_MANAGER");

        NodeExecutionOutput output = approvalHandler.execute(ctx, config, Map.of());

        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertNotNull(capturedSubmit.get());
        assertEquals(creatorId, capturedSubmit.get().getInitiatedBy());
        assertEquals("Ananya Verma", capturedSubmit.get().getInitiatedByName());
        assertEquals("Ananya Verma", output.getOutputData().get("createdByName"));
        assertEquals(Boolean.TRUE, output.getOutputData().get("chatNotified"));
        assertNotNull(capturedReq.get());
        String chatBody = capturedReq.get().getBodyAsString();
        assertTrue(chatBody.contains("Ananya Verma"));
        assertTrue(chatBody.contains("QUOTATION_SUBMITTED"));
    }

    @Test
    @DisplayName("Should return FAILED when remote Account invoice creation fails without continueOnError")
    void testAccountInvoiceFailsWhenRemoteFailsWithoutContinueOnError() {
        AccountInvoiceActionNodeHandler failingHandler = new AccountInvoiceActionNodeHandler(expressionEvaluator, objectMapper);
        failingHandler.setAccountServiceBaseUrl("http://127.0.0.1:1");

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("node_invoice_fail")
                .nodeType("erp:account:invoice:create")
                .fullContext(Map.of("$trigger", Map.of("amount", "1000")))
                .build();

        NodeExecutionOutput output = failingHandler.execute(ctx, new HashMap<>(), Map.of());
        assertEquals(AutomationStepStatus.FAILED, output.getStatus());
        assertTrue(output.getErrorMessage().contains("Account invoice remote creation failed"));
    }

    @Test
    @DisplayName("CRM lead SLA notification node must NOT post QUOTATION_REQUEST cards to Company Chat")
    void testNotificationNodeDoesNotPostQuotationRequestToChatByDefault() {
        List<String> calledPaths = new java.util.ArrayList<>();
        CommunicationServiceClient commClient = new CommunicationServiceClient(RestClient.builder().build()) {
            @Override
            public boolean postChatEvent(UUID companyId, String channelName, UUID senderId, String senderName,
                    String eventType, UUID referenceId, String content, List<UUID> notifyUserIds,
                    Boolean notifyChannelMembers, Boolean sendBellNotification, String notificationTitle,
                    String notificationMessage, Map<String, Object> metadata) {
                calledPaths.add("chat:" + eventType);
                return true;
            }

            @Override
            public boolean sendBellNotification(UUID tenantId, UUID recipientUserId, String type, String title,
                    String message, UUID referenceId, String referenceType) {
                calledPaths.add("bell:" + recipientUserId);
                return true;
            }
        };

        ErpActionNodeHandler commHandler = new ErpActionNodeHandler(expressionEvaluator);
        org.springframework.test.util.ReflectionTestUtils.setField(commClient, "communicationServiceUrl", "http://comm.local");
        org.springframework.test.util.ReflectionTestUtils.setField(commHandler, "communicationServiceClient", commClient);

        UUID salesMgrId = UUID.randomUUID();
        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .executionId(executionId)
                .nodeId("notify_crm_lead_created")
                .nodeType("connector:notification")
                .fullContext(Map.of("$trigger", Map.of(
                        "leadName", "TradeIndia Buyer",
                        "salesManagerId", salesMgrId.toString())))
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("postToChat", false);
        config.put("moduleName", "CRM");
        config.put("subject", "New Lead Created: TradeIndia Buyer");
        config.put("content", "First-touch SLA alert: New lead TradeIndia Buyer has been assigned.");

        NodeExecutionOutput output = commHandler.execute(ctx, config, Map.of());

        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals(Boolean.FALSE, output.getOutputData().get("chatDispatched"));
        assertTrue(calledPaths.stream().noneMatch(p -> p.startsWith("chat:")));
        assertTrue(calledPaths.contains("bell:" + salesMgrId));
    }
}
