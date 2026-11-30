package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import com.erp.workflow.automation.security.SsrfSafeHttpClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
                "amount", "25000.50"
        ));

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
                "amount", "75000.00"
        ));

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
        assertEquals("erp:account:invoice:create", nodeRegistry.getHandler("erp:account:invoice:create").get().getNodeType());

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
                "amount", "45000.00"
        ));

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
}
