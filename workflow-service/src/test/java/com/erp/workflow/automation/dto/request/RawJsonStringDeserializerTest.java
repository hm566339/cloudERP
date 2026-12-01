package com.erp.workflow.automation.dto.request;

import com.erp.workflow.common.dto.ApiRequest;
import com.erp.workflow.config.JacksonConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class RawJsonStringDeserializerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void updateDraftRequest_acceptsJsonObjectAndStringForDraftGraphAndTriggerConfig() throws Exception {
        String bodyWithObjects = """
                {
                  "name": "ERP Sales Order Automation",
                  "triggerType": "ERP_EVENT",
                  "triggerConfig": { "eventType": "SALES_ORDER_CREATED" },
                  "draftGraph": { "schemaVersion": "1.0", "nodes": [{"id": "t1"}], "edges": [] }
                }
                """;

        UpdateAutomationWorkflowDraftRequest fromObjects = objectMapper.readValue(
                bodyWithObjects, UpdateAutomationWorkflowDraftRequest.class);

        assertEquals("ERP Sales Order Automation", fromObjects.getName());
        assertNotNull(fromObjects.getDraftGraph());
        assertNotNull(fromObjects.getTriggerConfig());

        JsonNode parsedGraph = objectMapper.readTree(fromObjects.getDraftGraph());
        assertEquals("1.0", parsedGraph.get("schemaVersion").asText());
        assertEquals("t1", parsedGraph.get("nodes").get(0).get("id").asText());
        assertEquals("SALES_ORDER_CREATED", objectMapper.readTree(fromObjects.getTriggerConfig()).get("eventType").asText());

        String bodyWithStrings = """
                {
                  "name": "ERP Sales Order Automation",
                  "triggerConfig": "{\\"eventType\\":\\"SALES_ORDER_CREATED\\"}",
                  "draftGraph": "{\\"nodes\\":[],\\"edges\\":[]}"
                }
                """;

        UpdateAutomationWorkflowDraftRequest fromStrings = objectMapper.readValue(
                bodyWithStrings, UpdateAutomationWorkflowDraftRequest.class);
        assertEquals("{\"nodes\":[],\"edges\":[]}", fromStrings.getDraftGraph());
        assertEquals("{\"eventType\":\"SALES_ORDER_CREATED\"}", fromStrings.getTriggerConfig());
    }

    @Test
    void createAndTriggerRequests_acceptBothObjectPayloadAndAlias() throws Exception {
        String createJson = """
                {
                  "name": "Order Flow",
                  "triggerConfig": { "eventName": "sales.order.created" },
                  "draftGraph": { "nodes": [], "edges": [] }
                }
                """;
        CreateAutomationWorkflowRequest createReq = objectMapper.readValue(
                createJson, CreateAutomationWorkflowRequest.class);
        assertEquals("sales.order.created", objectMapper.readTree(createReq.getTriggerConfig()).get("eventName").asText());
        assertEquals(0, objectMapper.readTree(createReq.getDraftGraph()).get("nodes").size());

        String triggerJsonWithAlias = """
                {
                  "triggerSource": "MANUAL_TEST",
                  "payload": { "orderId": "ORD-1001", "amount": 75000.5 }
                }
                """;
        TriggerAutomationExecutionRequest triggerReq = objectMapper.readValue(
                triggerJsonWithAlias, TriggerAutomationExecutionRequest.class);
        JsonNode payloadNode = objectMapper.readTree(triggerReq.getTriggerPayload());
        assertEquals("ORD-1001", payloadNode.get("orderId").asText());
        assertEquals(75000.5, payloadNode.get("amount").asDouble());
    }

    @Test
    void publishWorkflowRequest_acceptsOmittedAndNullActivateImmediatelyUnderJackson3AndJacksonConfig() throws Exception {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jsonMapperBuilderCustomizer().customize(builder);
        JsonMapper jackson3Mapper = builder.build();

        String omittedJson = """
                {
                  "data": {
                    "changeSummary": "Production release"
                  }
                }
                """;
        ApiRequest<PublishAutomationWorkflowRequest> omittedReq = jackson3Mapper.readValue(
                omittedJson, new TypeReference<ApiRequest<PublishAutomationWorkflowRequest>>() {});
        assertNotNull(omittedReq.getData());
        assertEquals("Production release", omittedReq.getData().getChangeSummary());
        assertTrue(omittedReq.getData().isActivateImmediately());

        String nullActivateJson = """
                {
                  "data": {
                    "changeSummary": "Production release",
                    "activateImmediately": null
                  }
                }
                """;
        ApiRequest<PublishAutomationWorkflowRequest> nullReq = jackson3Mapper.readValue(
                nullActivateJson, new TypeReference<ApiRequest<PublishAutomationWorkflowRequest>>() {});
        assertNotNull(nullReq.getData());
        assertTrue(nullReq.getData().isActivateImmediately());

        String explicitFalseJson = """
                {
                  "data": {
                    "changeSummary": "Stage release",
                    "activateImmediately": false
                  }
                }
                """;
        ApiRequest<PublishAutomationWorkflowRequest> falseReq = jackson3Mapper.readValue(
                explicitFalseJson, new TypeReference<ApiRequest<PublishAutomationWorkflowRequest>>() {});
        assertNotNull(falseReq.getData());
        assertFalse(falseReq.getData().isActivateImmediately());
    }
}
