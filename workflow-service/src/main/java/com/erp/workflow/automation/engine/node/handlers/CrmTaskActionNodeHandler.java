package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Automation Studio Node Handler for CRM Service: Create Follow-Up Task.
 * Evaluates dynamic expressions and calls sales-crm POST /api/crm/tasks
 * scoped strictly by X-Company-Id / companyId.
 */
@Component
@Slf4j
public class CrmTaskActionNodeHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;
    private RestClient restClient;

    @Value("${crm.service.base-url:http://sales-crm:8086}")
    private String crmServiceBaseUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    public CrmTaskActionNodeHandler(RestrictedExpressionEvaluator expressionEvaluator) {
        this.expressionEvaluator = expressionEvaluator;
        this.restClient = RestClient.builder()
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                .build();
    }

    public void setRestClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public void setCrmServiceBaseUrl(String crmServiceBaseUrl) {
        this.crmServiceBaseUrl = crmServiceBaseUrl;
    }

    public void setInternalServiceToken(String internalServiceToken) {
        this.internalServiceToken = internalServiceToken;
    }

    @Override
    public String getNodeType() {
        return "erp:crm:task:create";
    }

    @Override
    @SuppressWarnings("unchecked")
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        if (context == null || context.getCompanyId() == null) {
            return NodeExecutionOutput.failure("Company context (companyId) is required for CRM Task creation.");
        }
        if (configuration == null) {
            configuration = new HashMap<>();
        }

        UUID companyId = context.getCompanyId();
        Map<String, Object> fullCtx = context.getFullContext();

        String title = resolveString(configuration, "title", fullCtx, null);
        if (!StringUtils.hasText(title)) {
            return NodeExecutionOutput.failure("Task title is required for erp:crm:task:create.");
        }

        String description = resolveString(configuration, "description", fullCtx, null);
        String taskType = resolveString(configuration, "taskType", fullCtx, "FOLLOW_UP").toUpperCase();
        String priority = resolveString(configuration, "priority", fullCtx, "MEDIUM").toUpperCase();
        String entityType = resolveString(configuration, "entityType", fullCtx,
                resolveString(configuration, "relatedEntityType", fullCtx, "OPPORTUNITY")).toUpperCase();

        String entityIdStr = resolveString(configuration, "entityId", fullCtx,
                resolveString(configuration, "relatedEntityId", fullCtx, null));
        if (!StringUtils.hasText(entityIdStr)) {
            entityIdStr = resolveFromTrigger(fullCtx, "opportunityId", "leadId", "documentId");
        }
        if (!StringUtils.hasText(entityIdStr)) {
            return NodeExecutionOutput.failure("Target entityId (e.g., $trigger.opportunityId) is required for erp:crm:task:create.");
        }

        UUID entityId;
        try {
            entityId = UUID.fromString(entityIdStr.trim());
        } catch (IllegalArgumentException ex) {
            return NodeExecutionOutput.failure("Invalid UUID for entityId: " + entityIdStr);
        }

        String dueOffset = resolveString(configuration, "dueOffset", fullCtx, null);
        int dueInDays = resolveInt(configuration, "dueInDays", fullCtx, 2);
        String dueDateStr = StringUtils.hasText(dueOffset)
                ? computeDueDateFromOffset(dueOffset)
                : LocalDate.now().plusDays(Math.max(0, dueInDays)).toString();

        String assignedToStr = resolveString(configuration, "assignedTo", fullCtx, null);
        if (!StringUtils.hasText(assignedToStr)) {
            assignedToStr = resolveFromTrigger(fullCtx, "ownerId", "ownerUserId");
        }

        Map<String, Object> reqBody = new HashMap<>();
        reqBody.put("title", title.trim());
        if (StringUtils.hasText(description)) {
            reqBody.put("description", description.trim());
        }
        reqBody.put("taskType", taskType);
        reqBody.put("priority", priority);
        reqBody.put("dueDate", dueDateStr);
        reqBody.put("dueInDays", dueInDays);
        if (StringUtils.hasText(dueOffset)) {
            reqBody.put("dueOffset", dueOffset.trim());
        }
        reqBody.put("entityType", entityType);
        reqBody.put("entityId", entityId);
        reqBody.put("createdBySource", "AUTOMATION");
        reqBody.put("idempotent", true);

        if (StringUtils.hasText(assignedToStr)) {
            try {
                reqBody.put("assignedToUserId", UUID.fromString(assignedToStr.trim()));
            } catch (IllegalArgumentException ignored) {
                log.debug("Ignoring non-UUID assignedTo value '{}' in CrmTaskActionNodeHandler", assignedToStr);
            }
        }

        String baseUrl = crmServiceBaseUrl.endsWith("/")
                ? crmServiceBaseUrl.substring(0, crmServiceBaseUrl.length() - 1)
                : crmServiceBaseUrl;

        Map<String, Object> wrappedRequest = new HashMap<>();
        wrappedRequest.put("data", reqBody);

        try {
            RestClient.RequestBodySpec postSpec = restClient.post()
                    .uri(baseUrl + "/api/crm/tasks?companyId=" + companyId)
                    .header("X-Company-Id", companyId.toString())
                    .contentType(MediaType.APPLICATION_JSON);
            if (StringUtils.hasText(internalServiceToken)) {
                postSpec = postSpec.header("X-Service-Token", internalServiceToken);
            }

            ResponseEntity<Map> resp = postSpec.body(wrappedRequest).retrieve().toEntity(Map.class);
            Map<String, Object> created = extractDataMap(resp.getBody());

            Map<String, Object> out = new HashMap<>();
            out.put("taskId", created.get("id"));
            out.put("title", created.getOrDefault("title", title.trim()));
            out.put("entityType", created.getOrDefault("entityType", entityType));
            out.put("entityId", created.getOrDefault("entityId", entityId.toString()));
            out.put("taskType", created.getOrDefault("taskType", taskType));
            out.put("priority", created.getOrDefault("priority", priority));
            out.put("dueDate", created.getOrDefault("dueDate", dueDateStr));
            out.put("assignedToUserId", created.get("assignedToUserId"));
            out.put("companyId", companyId);
            out.put("executedAt", LocalDateTime.now().toString());
            return NodeExecutionOutput.success(out);
        } catch (Exception ex) {
            log.error("Failed to execute erp:crm:task:create for company {}: {}", companyId, ex.getMessage(), ex);
            return NodeExecutionOutput.failure("Failed to create CRM task: " + ex.getMessage());
        }
    }

    private String resolveString(Map<String, Object> config, String key, Map<String, Object> ctx, String fallback) {
        Object raw = config.get(key);
        if (raw == null) {
            return fallback;
        }
        String rawStr = String.valueOf(raw);
        if (!StringUtils.hasText(rawStr)) {
            return fallback;
        }
        String resolved = expressionEvaluator.interpolateTemplate(rawStr, ctx);
        return StringUtils.hasText(resolved) ? resolved : fallback;
    }

    private int resolveInt(Map<String, Object> config, String key, Map<String, Object> ctx, int fallback) {
        Object raw = config.get(key);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        String resolved = expressionEvaluator.interpolateTemplate(String.valueOf(raw), ctx);
        if (!StringUtils.hasText(resolved)) {
            return fallback;
        }
        try {
            return Integer.parseInt(resolved.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    private String resolveFromTrigger(Map<String, Object> fullCtx, String... keys) {
        if (fullCtx == null) {
            return null;
        }
        Object triggerObj = fullCtx.get("$trigger");
        if (!(triggerObj instanceof Map<?, ?>)) {
            triggerObj = fullCtx.get("trigger");
        }
        if (triggerObj instanceof Map<?, ?> triggerMap) {
            for (String key : keys) {
                Object val = triggerMap.get(key);
                if (val != null && StringUtils.hasText(String.valueOf(val))) {
                    return String.valueOf(val);
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractDataMap(Map<String, Object> body) {
        if (body == null) {
            return CollectionsFallback.empty();
        }
        Object data = body.get("data");
        if (data instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return body;
    }

    private String computeDueDateFromOffset(String offsetStr) {
        String trimmed = offsetStr.trim().toLowerCase();
        if (trimmed.startsWith("+")) trimmed = trimmed.substring(1);
        try {
            if (trimmed.endsWith("h")) {
                long hours = Long.parseLong(trimmed.substring(0, trimmed.length() - 1).trim());
                return LocalDateTime.now().plusHours(Math.max(0, hours)).toLocalDate().toString();
            }
            if (trimmed.endsWith("d")) {
                long days = Long.parseLong(trimmed.substring(0, trimmed.length() - 1).trim());
                return LocalDate.now().plusDays(Math.max(0, days)).toString();
            }
            return LocalDate.now().plusDays(Math.max(0, Long.parseLong(trimmed))).toString();
        } catch (NumberFormatException e) {
            return LocalDate.now().plusDays(2).toString();
        }
    }

    private static final class CollectionsFallback {
        private static Map<String, Object> empty() {
            return new HashMap<>();
        }
    }
}
