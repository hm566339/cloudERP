package com.erp.workflow.automation.monitoring;

import com.erp.workflow.automation.debugger.AutomationDebuggerEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise Metrics & Telemetry Service for the Automation Engine.
 * Collects runtime counters, gauges, error rates, and duration histograms
 * for operational dashboards, Prometheus scrapers, and stuck-execution alerts.
 */
@Service
@Slf4j
public class AutomationMetricsService {

    private final AtomicLong executionsStarted = new AtomicLong(0);
    private final AtomicLong executionsCompleted = new AtomicLong(0);
    private final AtomicLong executionsFailed = new AtomicLong(0);
    private final AtomicLong executionsTimedOut = new AtomicLong(0);

    private final AtomicLong stepsExecuted = new AtomicLong(0);
    private final AtomicLong stepsFailed = new AtomicLong(0);
    private final AtomicLong totalDurationMs = new AtomicLong(0);

    // Active in-flight executions per tenant
    private final Map<String, AtomicLong> tenantActiveRuns = new ConcurrentHashMap<>();

    /**
     * Decoupled Spring Event Listener capturing live debugger events for metrics aggregation.
     */
    @EventListener
    public void onDebuggerEvent(AutomationDebuggerEvent event) {
        if (event == null || event.getEventType() == null) return;

        String companyKey = event.getCompanyId() != null ? event.getCompanyId().toString() : "unknown";

        switch (event.getEventType()) {
            case "EXECUTION_STARTED" -> {
                executionsStarted.incrementAndGet();
                tenantActiveRuns.computeIfAbsent(companyKey, k -> new AtomicLong(0)).incrementAndGet();
            }
            case "EXECUTION_COMPLETED" -> {
                executionsCompleted.incrementAndGet();
                decrementActive(companyKey);
                if (event.getDurationMs() != null) {
                    totalDurationMs.addAndGet(event.getDurationMs());
                }
            }
            case "EXECUTION_FAILED" -> {
                executionsFailed.incrementAndGet();
                decrementActive(companyKey);
            }
            case "EXECUTION_TIMED_OUT" -> {
                executionsTimedOut.incrementAndGet();
                decrementActive(companyKey);
            }
            case "NODE_COMPLETED" -> stepsExecuted.incrementAndGet();
            case "NODE_FAILED" -> {
                stepsExecuted.incrementAndGet();
                stepsFailed.incrementAndGet();
            }
        }
    }

    private void decrementActive(String companyKey) {
        AtomicLong count = tenantActiveRuns.get(companyKey);
        if (count != null) {
            count.updateAndGet(curr -> Math.max(0, curr - 1));
        }
    }

    /**
     * Returns a consolidated snapshot of operational telemetry for metrics endpoints.
     */
    public Map<String, Object> getMetricsSnapshot() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        long totalCompleted = executionsCompleted.get();
        long totalFailed = executionsFailed.get();
        long totalTimedOut = executionsTimedOut.get();
        long finishedTotal = totalCompleted + totalFailed + totalTimedOut;

        snapshot.put("executions_started_total", executionsStarted.get());
        snapshot.put("executions_completed_total", totalCompleted);
        snapshot.put("executions_failed_total", totalFailed);
        snapshot.put("executions_timed_out_total", totalTimedOut);
        snapshot.put("success_rate_percent", finishedTotal > 0 ? (double) totalCompleted / finishedTotal * 100.0 : 100.0);
        snapshot.put("average_duration_ms", totalCompleted > 0 ? (double) totalDurationMs.get() / totalCompleted : 0.0);

        snapshot.put("steps_executed_total", stepsExecuted.get());
        snapshot.put("steps_failed_total", stepsFailed.get());

        long activeTotal = tenantActiveRuns.values().stream().mapToLong(AtomicLong::get).sum();
        snapshot.put("active_in_flight_executions", activeTotal);

        return snapshot;
    }
}
