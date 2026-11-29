package com.erp.workflow.automation.debugger;

import com.erp.workflow.automation.security.SensitiveDataMasker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationBroadcasterAndDebuggerTest {

    private AutomationExecutionBroadcaster broadcaster;
    private AutomationWebSocketAuthInterceptor wsAuthInterceptor;
    private SensitiveDataMasker masker;
    private List<Object> publishedEvents;

    private UUID companyA;
    private UUID companyB;
    private UUID executionId;

    @BeforeEach
    void setUp() {
        companyA = UUID.randomUUID();
        companyB = UUID.randomUUID();
        executionId = UUID.randomUUID();

        masker = new SensitiveDataMasker();
        publishedEvents = new ArrayList<>();

        ApplicationEventPublisher eventPublisher = publishedEvents::add;
        broadcaster = new AutomationExecutionBroadcaster(masker, eventPublisher, null);
        wsAuthInterceptor = new AutomationWebSocketAuthInterceptor();
    }

    @Test
    @DisplayName("Should format canonical STOMP destination topics")
    void testTopicFormatting() {
        String execTopic = AutomationExecutionBroadcaster.getExecutionTopic(companyA, executionId);
        assertEquals("/topic/company." + companyA + ".automation.executions." + executionId, execTopic);

        UUID wfId = UUID.randomUUID();
        String wfTopic = AutomationExecutionBroadcaster.getWorkflowTopic(companyA, wfId);
        assertEquals("/topic/company." + companyA + ".automation.workflows."
                + wfTopic.substring(wfTopic.lastIndexOf('.') + 1), wfTopic);
    }

    @Test
    @DisplayName("Should authorize WebSocket subscription when user company matches topic company")
    void testAuthorizeMatchingCompanySubscription() {
        String topic = "/topic/company." + companyA + ".automation.executions." + executionId;
        assertDoesNotThrow(() -> wsAuthInterceptor.authorizeSubscription(topic, companyA, false));
    }

    @Test
    @DisplayName("Should block cross-tenant WebSocket subscription attempts")
    void testBlockCrossTenantSubscription() {
        // User belongs to Company B but attempts to subscribe to Company A's execution
        // stream
        String topic = "/topic/company." + companyA + ".automation.executions." + executionId;

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> wsAuthInterceptor.authorizeSubscription(topic, companyB, false));
        assertTrue(ex.getMessage().contains("Tenant isolation violation"));
    }

    @Test
    @DisplayName("Should permit SYSTEM_ADMIN across all tenant topics")
    void testPermitSystemAdminCrossTenant() {
        String topic = "/topic/company." + companyA + ".automation.executions." + executionId;
        assertDoesNotThrow(() -> wsAuthInterceptor.authorizeSubscription(topic, companyB, true));
    }

    @Test
    @DisplayName("Should register SSE subscriber and broadcast events with sensitive data redacted")
    void testSseRegistrationAndRedactedBroadcast() {
        SseEmitter emitter = broadcaster.registerSseSubscriber(companyA, executionId);
        assertNotNull(emitter);

        Map<String, Object> stepOutput = new HashMap<>();
        stepOutput.put("status", "SUCCESS");
        stepOutput.put("password", "Secret123!");
        stepOutput.put("apiKey", "mock_api_key_12345");

        broadcaster.broadcastNodeCompleted(
                companyA,
                UUID.randomUUID(),
                executionId,
                UUID.randomUUID(),
                "node_1",
                "http_request",
                120L,
                stepOutput,
                "default");

        assertEquals(1, publishedEvents.size());
        AutomationDebuggerEvent event = (AutomationDebuggerEvent) publishedEvents.get(0);
        assertEquals("NODE_COMPLETED", event.getEventType());
        assertEquals("node_1", event.getNodeId());
        assertEquals("SUCCESS", event.getPayload().get("status"));
        assertEquals("********", event.getPayload().get("password"));
        assertEquals("********", event.getPayload().get("apiKey"));
    }

    @Test
    @DisplayName("Should be autowirable by Spring ApplicationContext without NoUniqueBeanDefinitionException on Object")
    void testSpringAutowiringResolution() {
        org.springframework.context.annotation.AnnotationConfigApplicationContext ctx = new org.springframework.context.annotation.AnnotationConfigApplicationContext();
        ctx.registerBean("sensitiveDataMasker", SensitiveDataMasker.class);
        ctx.register(AutomationExecutionBroadcaster.class);
        ctx.registerBean("executionService",
                com.erp.workflow.automation.service.AutomationExecutionHistoryService.class,
                () -> (com.erp.workflow.automation.service.AutomationExecutionHistoryService) java.lang.reflect.Proxy
                        .newProxyInstance(
                                com.erp.workflow.automation.service.AutomationExecutionHistoryService.class
                                        .getClassLoader(),
                                new Class<?>[] {
                                        com.erp.workflow.automation.service.AutomationExecutionHistoryService.class },
                                (proxy, method, args) -> {
                                    if ("hashCode".equals(method.getName()))
                                        return 42;
                                    if ("equals".equals(method.getName()))
                                        return proxy == args[0];
                                    if ("toString".equals(method.getName()))
                                        return "ExecutionHistoryServiceStub";
                                    return null;
                                }));
        ctx.register(com.erp.workflow.automation.controller.AutomationExecutionHistoryController.class);
        ctx.refresh();

        AutomationExecutionBroadcaster instance = ctx.getBean(AutomationExecutionBroadcaster.class);
        assertNotNull(instance);
        com.erp.workflow.automation.controller.AutomationExecutionHistoryController controller = ctx
                .getBean(com.erp.workflow.automation.controller.AutomationExecutionHistoryController.class);
        assertNotNull(controller);
        ctx.close();
    }
}
