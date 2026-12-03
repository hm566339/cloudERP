package com.erp.workflow.automation.engine.runtime;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.entity.AutomationSchedule;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationScheduleRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.integration.account.GstComplianceContextClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;

/**
 * Executes active {@code SCHEDULE} automation workflows across companies on their configured cron cadence,
 * enriching GST compliance workflows with live summary data from account-main.
 */
@Component
@Slf4j
public class AutomationScheduleRunner {

    private final AutomationWorkflowRepository workflowRepository;
    private final AutomationWorkflowVersionRepository versionRepository;
    private final AutomationExecutionRepository executionRepository;
    private final AutomationScheduleRepository scheduleRepository;
    private final DurableExecutionCoordinator executionCoordinator;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private GstComplianceContextClient gstComplianceContextClient;

    @Autowired
    public AutomationScheduleRunner(
            AutomationWorkflowRepository workflowRepository,
            AutomationWorkflowVersionRepository versionRepository,
            AutomationExecutionRepository executionRepository,
            AutomationScheduleRepository scheduleRepository,
            DurableExecutionCoordinator executionCoordinator,
            ObjectMapper objectMapper) {
        this.workflowRepository = workflowRepository;
        this.versionRepository = versionRepository;
        this.executionRepository = executionRepository;
        this.scheduleRepository = scheduleRepository;
        this.executionCoordinator = executionCoordinator;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public void setGstComplianceContextClient(GstComplianceContextClient gstComplianceContextClient) {
        this.gstComplianceContextClient = gstComplianceContextClient;
    }

    @Scheduled(cron = "${automation.scheduler.cron:0 * * * * *}")
    @Transactional
    public void runDueSchedules() {
        runDueSchedulesAt(LocalDateTime.now());
    }

    @Transactional
    public int runDueSchedulesAt(LocalDateTime now) {
        List<AutomationWorkflow> scheduledWorkflows =
                workflowRepository.findByTriggerTypeAndStatusAndIsSystemTemplateFalseAndIsDeletedFalse(
                        AutomationTriggerType.SCHEDULE, AutomationWorkflowStatus.ACTIVE);
        if (scheduledWorkflows == null || scheduledWorkflows.isEmpty()) {
            return 0;
        }

        int triggeredCount = 0;
        for (AutomationWorkflow workflow : scheduledWorkflows) {
            if (workflow.getCompanyId() == null) {
                continue;
            }
            try {
                if (evaluateAndTriggerIfDue(workflow, now)) {
                    triggeredCount++;
                }
            } catch (Exception ex) {
                log.error("Failed evaluating scheduled workflow {} for company {}: {}",
                        workflow.getId(), workflow.getCompanyId(), ex.getMessage(), ex);
            }
        }
        return triggeredCount;
    }

    private boolean evaluateAndTriggerIfDue(AutomationWorkflow workflow, LocalDateTime now) {
        ScheduleSpec spec = resolveScheduleSpec(workflow);
        if (spec == null || !StringUtils.hasText(spec.cronExpression)) {
            return false;
        }

        CronExpression parsedCron;
        try {
            parsedCron = CronExpression.parse(normalizeCronExpression(spec.cronExpression));
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid cron expression '{}' on workflow {}: {}",
                    spec.cronExpression, workflow.getId(), ex.getMessage());
            return false;
        }

        ZoneId zoneId = resolveZoneId(spec.timezone);
        ZonedDateTime zonedNow = now.atZone(zoneId);
        AutomationSchedule schedule = scheduleRepository
                .findByWorkflow_IdAndCompanyId(workflow.getId(), workflow.getCompanyId())
                .orElse(null);

        if (schedule == null) {
            ZonedDateTime nextZoned = parsedCron.next(zonedNow.minusSeconds(1));
            LocalDateTime nextRunAt = nextZoned != null ? nextZoned.toLocalDateTime() : null;
            schedule = AutomationSchedule.builder()
                    .companyId(workflow.getCompanyId())
                    .workflow(workflow)
                    .cronExpression(spec.cronExpression)
                    .timezone(zoneId.getId())
                    .isActive(true)
                    .nextRunAt(nextRunAt)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            scheduleRepository.save(schedule);

            // If exact current minute matches nextRunAt, trigger immediately; otherwise wait for nextRunAt
            if (nextRunAt == null || nextRunAt.isAfter(now)) {
                return false;
            }
        } else if (!Boolean.TRUE.equals(schedule.getIsActive())) {
            return false;
        } else if (schedule.getNextRunAt() != null && now.isBefore(schedule.getNextRunAt())) {
            return false;
        }

        triggerScheduledWorkflow(workflow, spec, now);

        ZonedDateTime nextAfter = parsedCron.next(zonedNow.plusSeconds(1));
        schedule.setCronExpression(spec.cronExpression);
        schedule.setTimezone(zoneId.getId());
        schedule.setLastRunAt(now);
        schedule.setNextRunAt(nextAfter != null ? nextAfter.toLocalDateTime() : null);
        schedule.setUpdatedAt(now);
        scheduleRepository.save(schedule);
        return true;
    }

    @Transactional
    public AutomationExecution triggerScheduledWorkflow(AutomationWorkflow workflow, LocalDateTime scheduledAt) {
        ScheduleSpec spec = resolveScheduleSpec(workflow);
        return triggerScheduledWorkflow(workflow, spec, scheduledAt != null ? scheduledAt : LocalDateTime.now());
    }

    private AutomationExecution triggerScheduledWorkflow(
            AutomationWorkflow workflow, ScheduleSpec spec, LocalDateTime scheduledAt) {
        UUID companyId = workflow.getCompanyId();
        AutomationWorkflowVersion version = null;
        if (versionRepository != null) {
            version = versionRepository
                    .findTopByWorkflow_IdAndCompanyIdOrderByVersionNumberDesc(workflow.getId(), companyId)
                    .orElse(null);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventName", "SCHEDULED_RUN");
        payload.put("workflowId", workflow.getId() != null ? workflow.getId().toString() : null);
        payload.put("workflowName", workflow.getName());
        payload.put("templateKey", workflow.getTemplateKey());
        payload.put("companyId", companyId.toString());
        payload.put("scheduledAt", scheduledAt.toString());
        if (spec != null) {
            payload.put("cronExpression", spec.cronExpression);
            payload.put("timezone", spec.timezone);
        }

        if (isGstWorkflow(workflow) && gstComplianceContextClient != null) {
            Map<String, Object> gstSummary = gstComplianceContextClient.fetchComplianceSummary(companyId);
            if (gstSummary != null) {
                payload.putAll(gstSummary);
            }
        }

        String payloadJson = "{}";
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (Exception ignored) {
        }

        AutomationExecution execution = AutomationExecution.builder()
                .companyId(companyId)
                .workflow(workflow)
                .workflowVersion(version)
                .status(AutomationExecutionStatus.QUEUED)
                .triggerSource(AutomationTriggerSource.SCHEDULE)
                .triggerPayload(payloadJson)
                .contextData(payloadJson)
                .startedAt(scheduledAt)
                .build();

        AutomationExecution saved = executionRepository.save(execution);
        return executionCoordinator.executeRun(saved.getId(), companyId);
    }

    private boolean isGstWorkflow(AutomationWorkflow workflow) {
        if (workflow == null) return false;
        if ("GST".equalsIgnoreCase(workflow.getFolderName())) return true;
        if (workflow.getTemplateKey() != null && workflow.getTemplateKey().toUpperCase(Locale.ROOT).startsWith("GST_")) {
            return true;
        }
        return workflow.getName() != null && workflow.getName().toUpperCase(Locale.ROOT).contains("GST");
    }

    private ScheduleSpec resolveScheduleSpec(AutomationWorkflow workflow) {
        String cron = null;
        String tz = "Asia/Kolkata";

        if (StringUtils.hasText(workflow.getTriggerConfig())) {
            try {
                JsonNode cfg = objectMapper.readTree(workflow.getTriggerConfig());
                if (cfg.hasNonNull("cronExpression") && StringUtils.hasText(cfg.get("cronExpression").asText())) {
                    cron = cfg.get("cronExpression").asText().trim();
                }
                if (cfg.hasNonNull("timezone") && StringUtils.hasText(cfg.get("timezone").asText())) {
                    tz = cfg.get("timezone").asText().trim();
                }
            } catch (Exception ignored) {
            }
        }

        if (!StringUtils.hasText(cron) && StringUtils.hasText(workflow.getDraftGraph())) {
            try {
                JsonNode graph = objectMapper.readTree(workflow.getDraftGraph());
                JsonNode nodes = graph.get("nodes");
                if (nodes != null && nodes.isArray()) {
                    for (JsonNode n : nodes) {
                        String type = n.hasNonNull("type") ? n.get("type").asText() : "";
                        if (type.toLowerCase(Locale.ROOT).contains("schedule")) {
                            JsonNode cfg = n.get("configuration");
                            if (cfg != null) {
                                if (cfg.hasNonNull("cronExpression")) {
                                    cron = cfg.get("cronExpression").asText().trim();
                                }
                                if (cfg.hasNonNull("timezone") && StringUtils.hasText(cfg.get("timezone").asText())) {
                                    tz = cfg.get("timezone").asText().trim();
                                }
                            }
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        return StringUtils.hasText(cron) ? new ScheduleSpec(cron, tz) : null;
    }

    static String normalizeCronExpression(String expr) {
        String trimmed = expr.trim().replaceAll("\\s+", " ");
        String[] parts = trimmed.split(" ");
        if (parts.length == 5) {
            // Convert 5-field Unix cron (min hour dom mon dow) to 6-field Spring cron (sec min hour dom mon dow)
            return "0 " + trimmed;
        }
        return trimmed;
    }

    private ZoneId resolveZoneId(String tz) {
        if (StringUtils.hasText(tz)) {
            try {
                return ZoneId.of(tz.trim());
            } catch (Exception ignored) {
            }
        }
        return ZoneId.of("UTC");
    }

    private record ScheduleSpec(String cronExpression, String timezone) {}
}
