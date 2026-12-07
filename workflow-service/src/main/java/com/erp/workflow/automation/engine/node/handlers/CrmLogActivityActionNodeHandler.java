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

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Automation Studio Node Handler for CRM Service: Log Automated Timeline Activity.
 * Evaluates dynamic expressions and calls sales-crm POST /api/crm/activities
 * scoped strictly by X-Company-Id / companyId.
 */
@Component
@Slf4j
public class CrmLogActivityActionNodeHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;
    private RestClient restClient;

    @Value("${crm.service.base-url:http://sales-crm:8086}")
    private String crmServiceBaseUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    public CrmLogActivityActionNodeHandler(RestrictedExpressionEvaluator expressionEvaluator) {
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
        return "erp:crm:activity:log";
    }

    @Override
    @SuppressWarnings("unchecked")
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        if (context == null || context.getCompanyId() == null) {
            return NodeExecutionOutput.failure("Company context (companyId) is required for CRM Activity logging.");
        }
        if (configuration == null) {
            configuration = new HashMap<>();
        }

        UUID companyId = context.getCompanyId();
        Map<String, Object> fullCtx = context.getFullContext();

        String subject = resolveString(configuration, "subject", fullCtx, "Automated CRM Activity");
        String notes = resolveString(configuration, "notes", fullCtx,
                resolveString(configuration, "description", fullCtx, null));
        String activityType = resolveString(configuration, "activityType", fullCtx, "NOTE").toUpperCase();
        String entityType = resolveString(configuration, "entityType", fullCtx,
                resolveString(configuration, "relatedEntityType", fullCtx, "LEAD")).toUpperCase();

        String entityIdStr = resolveString(configuration, "entityId", fullCtx,
                resolveString(configuration, "relatedEntityId", fullCtx, null));
        if (!StringUtils.hasText(entityIdStr)) {
            entityIdStr = "OPPORTUNITY".equals(entityType)
                    ? resolveFromTrigger(fullCtx, "opportunityId", "documentId", "leadId")
                    : resolveFromTrigger(fullCtx, "leadId", "opportunityId", "documentId");
        }
        if (!StringUtils.hasText(entityIdStr)) {
            return NodeExecutionOutput.failure("Target entityId is required for erp:crm:activity:log.");
        }

        UUID entityId;
        try {
            entityId = UUID.fromString(entityIdStr.trim());
        } catch (IllegalArgumentException ex) {
            return NodeExecutionOutput.failure("Invalid UUID for entityId: " + entityIdStr);
        }

        Map<String, Object> reqBody = new HashMap<>();
        reqBody.put("entityType", entityType);
        reqBody.put("entityId", entityId);
        reqBody.put("activityType", activityType);
        reqBody.put("subject", subject.trim());
        if (StringUtils.hasText(notes)) {
            reqBody.put("description", notes.trim());
            reqBody.put("notes", notes.trim());
        }
        reqBody.put("isAutomated", true);

        String baseUrl = crmServiceBaseUrl.endsWith("/")
                ? crmServiceBaseUrl.substring(0, crmServiceBaseUrl.length() - 1)
                : crmServiceBaseUrl;

        Map<String, Object> wrappedRequest = new HashMap<>();
        wrappedRequest.put("data", reqBody);

        try {
            RestClient.RequestBodySpec postSpec = restClient.post()
                    .uri(baseUrl + "/api/crm/activities?companyId=" + companyId)
                    .header("X-Company-Id", companyId.toString())
                    .contentType(MediaType.APPLICATION_JSON);
            if (StringUtils.hasText(internalServiceToken)) {
                postSpec = postSpec.header("X-Service-Token", internalServiceToken);
            }

            ResponseEntity<Map> resp = postSpec.body(wrappedRequest).retrieve().toEntity(Map.class);
            Map<String, Object> created = extractDataMap(resp.getBody());

            Map<String, Object> out = new HashMap<>();
            out.put("activityId", created.get("id"));
            out.put("entityType", created.getOrDefault("entityType", entityType));
            out.put("entityId", created.getOrDefault("entityId", entityId.toString()));
            out.put("activityType", created.getOrDefault("activityType", activityType));
            out.put("subject", created.getOrDefault("subject", subject.trim()));
            out.put("isAutomated", true);
            out.put("companyId", companyId);
            out.put("executedAt", LocalDateTime.now().toString());
            return NodeExecutionOutput.success(out);
        } catch (Exception ex) {
            log.error("Failed to execute erp:crm:activity:log for company {}: {}", companyId, ex.getMessage(), ex);
            return NodeExecutionOutput.failure("Failed to log CRM activity: " + ex.getMessage());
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
            return new HashMap<>();
        }
        Object data = body.get("data");
        if (data instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return body;
    }
}
