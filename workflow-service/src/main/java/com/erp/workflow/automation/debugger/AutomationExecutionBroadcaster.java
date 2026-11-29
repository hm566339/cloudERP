package com.erp.workflow.automation.debugger;

import com.erp.workflow.automation.security.SensitiveDataMasker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Real-time Execution Broadcaster for live workflow debugging.
 * Broadcasts execution lifecycle and step traces over:
 * 1. STOMP / WebSocket topics: /topic/company.{companyId}.automation.executions.{executionId}
 * 2. HTTP Server-Sent Events (SSE) emitters
 * 3. Spring ApplicationEventPublisher for internal decoupled subscribers
 *
 * Enforces server-side tenant isolation and redacts all sensitive fields before publishing.
 */
@Component
@Slf4j
public class AutomationExecutionBroadcaster {

    private final SensitiveDataMasker sensitiveDataMasker;
    private final ApplicationEventPublisher eventPublisher;
    private final Object simpMessagingTemplate; // Injected dynamically if available to avoid compile-time hard dependency

    // Active SSE emitters keyed by companyId -> executionId -> List<SseEmitter>
    private final Map<UUID, Map<UUID, List<SseEmitter>>> sseSubscribers = new ConcurrentHashMap<>();

    @Autowired
    public AutomationExecutionBroadcaster(
            SensitiveDataMasker sensitiveDataMasker,
            ApplicationEventPublisher eventPublisher,
            ApplicationContext applicationContext) {
        this.sensitiveDataMasker = sensitiveDataMasker;
        this.eventPublisher = eventPublisher;
        this.simpMessagingTemplate = resolveMessagingTemplate(applicationContext);
    }

    public AutomationExecutionBroadcaster(
            SensitiveDataMasker sensitiveDataMasker,
            ApplicationEventPublisher eventPublisher,
            Object simpMessagingTemplate) {
        this.sensitiveDataMasker = sensitiveDataMasker;
        this.eventPublisher = eventPublisher;
        this.simpMessagingTemplate = simpMessagingTemplate;
    }

    private static Object resolveMessagingTemplate(ApplicationContext context) {
        if (context == null) {
            return null;
        }
        try {
            if (context.containsBean("simpMessagingTemplate")) {
                return context.getBean("simpMessagingTemplate");
            }
            if (context.containsBean("brokerMessagingTemplate")) {
                return context.getBean("brokerMessagingTemplate");
            }
        } catch (Exception ex) {
            log.debug("SimpMessagingTemplate bean could not be resolved from ApplicationContext: {}", ex.getMessage());
        }
        return null;
    }

    /**
     * Constructs the canonical tenant-isolated STOMP topic for an execution run.
     */
    public static String getExecutionTopic(UUID companyId, UUID executionId) {
        return "/topic/company." + companyId + ".automation.executions." + executionId;
    }

    /**
     * Constructs the canonical tenant-isolated STOMP topic for a workflow.
     */
    public static String getWorkflowTopic(UUID companyId, UUID workflowId) {
        return "/topic/company." + companyId + ".automation.workflows." + workflowId;
    }

    /**
     * Registers a Server-Sent Events (SSE) subscriber for live trace streaming.
     */
    public SseEmitter registerSseSubscriber(UUID companyId, UUID executionId) {
        if (companyId == null || executionId == null) {
            throw new IllegalArgumentException("CompanyId and ExecutionId are required for SSE subscription");
        }

        SseEmitter emitter = new SseEmitter(180_000L); // 3 minutes timeout

        sseSubscribers
                .computeIfAbsent(companyId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(executionId, k -> new CopyOnWriteArrayList<>())
                .add(emitter);

        emitter.onCompletion(() -> removeSseSubscriber(companyId, executionId, emitter));
        emitter.onTimeout(() -> removeSseSubscriber(companyId, executionId, emitter));
        emitter.onError(ex -> removeSseSubscriber(companyId, executionId, emitter));

        // Send initial connected handshake event
        try {
            emitter.send(SseEmitter.event()
                    .name("CONNECTED")
                    .data(Map.of(
                            "status", "CONNECTED",
                            "companyId", companyId.toString(),
                            "executionId", executionId.toString(),
                            "timestamp", LocalDateTime.now().toString()
                    )));
        } catch (IOException e) {
            removeSseSubscriber(companyId, executionId, emitter);
        }

        return emitter;
    }

    private void removeSseSubscriber(UUID companyId, UUID executionId, SseEmitter emitter) {
        Map<UUID, List<SseEmitter>> execMap = sseSubscribers.get(companyId);
        if (execMap != null) {
            List<SseEmitter> list = execMap.get(executionId);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    execMap.remove(executionId);
                }
            }
            if (execMap.isEmpty()) {
                sseSubscribers.remove(companyId);
            }
        }
    }

    // =========================================================================
    // Broadcast Dispatch Methods
    // =========================================================================

    public void broadcastExecutionStarted(UUID companyId, UUID workflowId, UUID executionId, Integer versionNumber, String triggerSource) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_STARTED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .versionNumber(versionNumber)
                .status("RUNNING")
                .payload(Map.of("triggerSource", triggerSource != null ? triggerSource : "UNKNOWN"))
                .build();
        publishEvent(event);
    }

    public void broadcastNodeQueued(UUID companyId, UUID workflowId, UUID executionId, String nodeId, String nodeType, String nodeName) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("NODE_QUEUED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .nodeId(nodeId)
                .nodeType(nodeType)
                .nodeName(nodeName)
                .status("QUEUED")
                .build();
        publishEvent(event);
    }

    public void broadcastNodeStarted(UUID companyId, UUID workflowId, UUID executionId, UUID stepId, String nodeId, String nodeType, String nodeName) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("NODE_RUNNING")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .stepId(stepId)
                .nodeId(nodeId)
                .nodeType(nodeType)
                .nodeName(nodeName)
                .status("RUNNING")
                .build();
        publishEvent(event);
    }

    public void broadcastNodeCompleted(UUID companyId, UUID workflowId, UUID executionId, UUID stepId, String nodeId, String nodeType, Long durationMs, Map<String, Object> outputData, String selectedBranch) {
        Map<String, Object> sanitizedOutput = outputData != null ? sensitiveDataMasker.maskMap(outputData) : null;
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("NODE_COMPLETED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .stepId(stepId)
                .nodeId(nodeId)
                .nodeType(nodeType)
                .status("COMPLETED")
                .durationMs(durationMs)
                .selectedBranch(selectedBranch)
                .payload(sanitizedOutput)
                .build();
        publishEvent(event);
    }

    public void broadcastNodeFailed(UUID companyId, UUID workflowId, UUID executionId, UUID stepId, String nodeId, String nodeType, Long durationMs, String errorMessage) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("NODE_FAILED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .stepId(stepId)
                .nodeId(nodeId)
                .nodeType(nodeType)
                .status("FAILED")
                .durationMs(durationMs)
                .errorMessage(sensitiveDataMasker.maskStringValue(errorMessage))
                .build();
        publishEvent(event);
    }

    public void broadcastNodeSkipped(UUID companyId, UUID workflowId, UUID executionId, String nodeId, String reason) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("NODE_SKIPPED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .nodeId(nodeId)
                .status("SKIPPED")
                .errorMessage(reason)
                .build();
        publishEvent(event);
    }

    public void broadcastBranchEvaluated(UUID companyId, UUID workflowId, UUID executionId, String nodeId, String selectedBranch) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("BRANCH_EVALUATED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .nodeId(nodeId)
                .selectedBranch(selectedBranch)
                .build();
        publishEvent(event);
    }

    public void broadcastExecutionCompleted(UUID companyId, UUID workflowId, UUID executionId, Long durationMs) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_COMPLETED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .status("COMPLETED")
                .durationMs(durationMs)
                .build();
        publishEvent(event);
    }

    public void broadcastExecutionFailed(UUID companyId, UUID workflowId, UUID executionId, Long durationMs, String errorMessage) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_FAILED")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .status("FAILED")
                .durationMs(durationMs)
                .errorMessage(sensitiveDataMasker.maskStringValue(errorMessage))
                .build();
        publishEvent(event);
    }

    public void broadcastExecutionTimedOut(UUID companyId, UUID workflowId, UUID executionId, Long durationMs, String errorMessage) {
        AutomationDebuggerEvent event = AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_TIMED_OUT")
                .companyId(companyId)
                .workflowId(workflowId)
                .executionId(executionId)
                .status("TIMED_OUT")
                .durationMs(durationMs)
                .errorMessage(sensitiveDataMasker.maskStringValue(errorMessage))
                .build();
        publishEvent(event);
    }

    /**
     * Publishes the debugger event to STOMP topic, SSE emitters, and Spring event bus.
     */
    public void publishEvent(AutomationDebuggerEvent event) {
        if (event == null || event.getCompanyId() == null || event.getExecutionId() == null) {
            log.warn("Cannot publish event with missing tenant or execution context: {}", event);
            return;
        }

        // 1. Send via STOMP / WebSocket if template exists
        sendToStompBroker(event);

        // 2. Send to active SSE emitters
        sendToSseSubscribers(event);

        // 3. Publish to local Spring Application Context
        if (eventPublisher != null) {
            eventPublisher.publishEvent(event);
        }

        log.debug("Live debugger event dispatched | companyId={} | executionId={} | type={} | node={}",
                event.getCompanyId(), event.getExecutionId(), event.getEventType(), event.getNodeId());
    }

    private void sendToStompBroker(AutomationDebuggerEvent event) {
        if (simpMessagingTemplate == null) {
            return;
        }
        try {
            String destination = getExecutionTopic(event.getCompanyId(), event.getExecutionId());
            // Reflectively invoke convertAndSend(destination, payload) to remain independent of compile-time broker classes
            Method method = simpMessagingTemplate.getClass().getMethod("convertAndSend", String.class, Object.class);
            method.invoke(simpMessagingTemplate, destination, event);
        } catch (Exception ex) {
            log.debug("Could not dispatch to STOMP messaging template: {}", ex.getMessage());
        }
    }

    private void sendToSseSubscribers(AutomationDebuggerEvent event) {
        Map<UUID, List<SseEmitter>> companyMap = sseSubscribers.get(event.getCompanyId());
        if (companyMap == null) return;

        List<SseEmitter> emitters = companyMap.get(event.getExecutionId());
        if (emitters == null || emitters.isEmpty()) return;

        List<SseEmitter> deadEmitters = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(event.getEventType())
                        .id(event.getEventId().toString())
                        .data(event));
            } catch (Exception ex) {
                deadEmitters.add(emitter);
            }
        }

        if (!deadEmitters.isEmpty()) {
            emitters.removeAll(deadEmitters);
        }
    }
}
