package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.automation.enums.AutomationStepStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CrmActionNodeHandlersTest {

    private RestrictedExpressionEvaluator evaluator;
    private CrmTaskActionNodeHandler taskHandler;
    private CrmLogActivityActionNodeHandler activityHandler;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        evaluator = new RestrictedExpressionEvaluator();
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        taskHandler = new CrmTaskActionNodeHandler(evaluator);
        taskHandler.setRestClient(client);
        taskHandler.setCrmServiceBaseUrl("http://sales-crm:8086");
        taskHandler.setInternalServiceToken("test-token");

        activityHandler = new CrmLogActivityActionNodeHandler(evaluator);
        activityHandler.setRestClient(client);
        activityHandler.setCrmServiceBaseUrl("http://sales-crm:8086");
        activityHandler.setInternalServiceToken("test-token");
    }

    @Test
    void taskHandlerEvaluatesExpressionsAndForwardsCompanyHeader() {
        UUID companyId = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();

        mockServer.expect(requestTo("http://sales-crm:8086/api/crm/tasks?companyId=" + companyId))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Company-Id", companyId.toString()))
                .andExpect(header("X-Service-Token", "test-token"))
                .andRespond(withSuccess(
                        "{\"success\":true,\"data\":{\"id\":\"" + taskId + "\",\"title\":\"First call with Rahul\",\"entityType\":\"LEAD\",\"entityId\":\"" + leadId + "\"}}",
                        MediaType.APPLICATION_JSON));

        Map<String, Object> trigger = new HashMap<>();
        trigger.put("leadId", leadId.toString());
        trigger.put("fullName", "Rahul");
        trigger.put("ownerId", ownerId.toString());

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .fullContext(Map.of("$trigger", trigger))
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("title", "First call with {{ $trigger.fullName }}");
        config.put("taskType", "CALL");
        config.put("priority", "HIGH");
        config.put("dueOffset", "+2h");
        config.put("entityType", "LEAD");
        config.put("entityId", "{{ $trigger.leadId }}");
        config.put("assignedTo", "{{ $trigger.ownerId }}");

        NodeExecutionOutput output = taskHandler.execute(ctx, config, Map.of());
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals(taskId.toString(), String.valueOf(output.getOutputData().get("taskId")));
        assertEquals("First call with Rahul", output.getOutputData().get("title"));
        mockServer.verify();
    }

    @Test
    void activityHandlerEvaluatesExpressionsAndForwardsCompanyHeader() {
        UUID companyId = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();
        UUID activityId = UUID.randomUUID();

        mockServer.expect(requestTo("http://sales-crm:8086/api/crm/activities?companyId=" + companyId))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Company-Id", companyId.toString()))
                .andExpect(header("X-Service-Token", "test-token"))
                .andRespond(withSuccess(
                        "{\"success\":true,\"data\":{\"id\":\"" + activityId + "\",\"entityType\":\"LEAD\",\"entityId\":\"" + leadId + "\",\"activityType\":\"NOTE\",\"subject\":\"Auto-qualified as Hot Lead\"}}",
                        MediaType.APPLICATION_JSON));

        Map<String, Object> trigger = new HashMap<>();
        trigger.put("leadId", leadId.toString());
        trigger.put("score", 85);

        NodeExecutionContext ctx = NodeExecutionContext.builder()
                .companyId(companyId)
                .fullContext(Map.of("$trigger", trigger))
                .build();

        Map<String, Object> config = new HashMap<>();
        config.put("activityType", "NOTE");
        config.put("entityType", "LEAD");
        config.put("entityId", "{{ $trigger.leadId }}");
        config.put("subject", "Auto-qualified as Hot Lead");
        config.put("notes", "Auto-qualified as Hot Lead (Score: {{ $trigger.score }})");

        NodeExecutionOutput output = activityHandler.execute(ctx, config, Map.of());
        assertEquals(AutomationStepStatus.COMPLETED, output.getStatus());
        assertEquals(activityId.toString(), String.valueOf(output.getOutputData().get("activityId")));
        assertEquals(true, output.getOutputData().get("isAutomated"));
        mockServer.verify();
    }
}
