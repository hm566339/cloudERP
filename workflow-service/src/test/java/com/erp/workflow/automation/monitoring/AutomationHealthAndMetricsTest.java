package com.erp.workflow.automation.monitoring;

import com.erp.workflow.automation.debugger.AutomationDebuggerEvent;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationHealthAndMetricsTest {

    private AutomationHealthIndicator healthIndicator;
    private AutomationMetricsService metricsService;
    private AutomationNodeRegistry nodeRegistry;
    private AutomationExecutionRepository executionRepository;
    private List<AutomationExecution> runningList;

    @BeforeEach
    void setUp() {
        runningList = new ArrayList<>();
        nodeRegistry = new AutomationNodeRegistry(Collections.emptyList());

        executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    if ("searchExecutions".equals(method.getName())) {
                        return new PageImpl<>(runningList);
                    }
                    return null;
                }
        );

        healthIndicator = new AutomationHealthIndicator(nodeRegistry, executionRepository);
        metricsService = new AutomationMetricsService();
    }

    @Test
    @DisplayName("Should report DOWN if no node handlers registered")
    void testHealthDownWhenNoNodes() {
        Health health = healthIndicator.health();
        assertEquals(Status.DOWN, health.getStatus());
        assertTrue(health.getDetails().containsKey("reason"));
    }

    @Test
    @DisplayName("Should track metrics and calculate success rate and average duration")
    void testMetricsServiceTelemetry() {
        UUID companyId = UUID.randomUUID();
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();

        // Execution 1 starts and completes in 200ms
        metricsService.onDebuggerEvent(AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_STARTED")
                .companyId(companyId)
                .executionId(exec1)
                .build());

        metricsService.onDebuggerEvent(AutomationDebuggerEvent.builder()
                .eventType("NODE_COMPLETED")
                .companyId(companyId)
                .executionId(exec1)
                .build());

        metricsService.onDebuggerEvent(AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_COMPLETED")
                .companyId(companyId)
                .executionId(exec1)
                .durationMs(200L)
                .build());

        // Execution 2 starts and fails in 400ms
        metricsService.onDebuggerEvent(AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_STARTED")
                .companyId(companyId)
                .executionId(exec2)
                .build());

        metricsService.onDebuggerEvent(AutomationDebuggerEvent.builder()
                .eventType("EXECUTION_FAILED")
                .companyId(companyId)
                .executionId(exec2)
                .durationMs(400L)
                .build());

        Map<String, Object> snapshot = metricsService.getMetricsSnapshot();
        assertNotNull(snapshot);
        assertEquals(2L, snapshot.get("executions_started_total"));
        assertEquals(1L, snapshot.get("executions_completed_total"));
        assertEquals(1L, snapshot.get("executions_failed_total"));
        assertEquals(50.0, (Double) snapshot.get("success_rate_percent"), 0.01);
        assertEquals(200.0, (Double) snapshot.get("average_duration_ms"), 0.01);
        assertEquals(0L, snapshot.get("active_in_flight_executions"));
    }
}
