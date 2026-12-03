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
import java.util.*;

/**
 * Automation Studio Node Handler for CRM Service: Create or Link Account.
 * Performs an idempotent lookup by company/account name or email before creating a new CRM Account,
 * scoped strictly by X-Company-Id / companyId.
 */
@Component
@Slf4j
public class CrmAccountActionNodeHandler implements NodeExecutionHandler {

    private final RestrictedExpressionEvaluator expressionEvaluator;
    private RestClient restClient;

    @Value("${crm.service.base-url:http://sales-crm:8086}")
    private String crmServiceBaseUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    public CrmAccountActionNodeHandler(RestrictedExpressionEvaluator expressionEvaluator) {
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
        return "erp:crm:account:create";
    }

    @Override
    @SuppressWarnings("unchecked")
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        if (context == null || context.getCompanyId() == null) {
            return NodeExecutionOutput.failure("Company context (companyId) is required for CRM Account operations.");
        }
        if (configuration == null) {
            configuration = new HashMap<>();
        }

        UUID companyId = context.getCompanyId();
        Map<String, Object> fullCtx = context.getFullContext();
        String accountName = resolveString(configuration, "accountName", fullCtx,
                resolveString(configuration, "companyName", fullCtx, null));
        if (!StringUtils.hasText(accountName)) {
            return NodeExecutionOutput.failure("accountName (or companyName) is required to create a CRM Account.");
        }
        String email = resolveString(configuration, "email", fullCtx, null);
        String phone = resolveString(configuration, "phone", fullCtx, null);
        String industry = resolveString(configuration, "industry", fullCtx, null);
        String assignedTo = resolveString(configuration, "ownerUserId", fullCtx,
                resolveString(configuration, "assignedTo", fullCtx, null));

        String baseUrl = crmServiceBaseUrl.endsWith("/")
                ? crmServiceBaseUrl.substring(0, crmServiceBaseUrl.length() - 1)
                : crmServiceBaseUrl;

        try {
            // 1. Idempotent lookup for existing account by name or email
            String lookupUrl = baseUrl + "/api/crm/accounts?companyId=" + companyId
                    + "&search=" + java.net.URLEncoder.encode(accountName.trim(), java.nio.charset.StandardCharsets.UTF_8);
            RestClient.RequestHeadersSpec<?> getSpec = restClient.get()
                    .uri(lookupUrl)
                    .header("X-Company-Id", companyId.toString());
            if (StringUtils.hasText(internalServiceToken)) {
                getSpec = getSpec.header("X-Service-Token", internalServiceToken);
            }
            ResponseEntity<Map> lookupResp = getSpec.retrieve().toEntity(Map.class);
            Map<String, Object> matched = findMatchingAccount(lookupResp.getBody(), accountName, email);
            if (matched != null) {
                Map<String, Object> out = new HashMap<>();
                out.put("accountId", matched.get("id"));
                out.put("accountName", matched.getOrDefault("accountName", accountName));
                out.put("deduplicated", true);
                out.put("created", false);
                out.put("executedAt", LocalDateTime.now().toString());
                out.put("companyId", companyId);
                return NodeExecutionOutput.success(out);
            }

            // 2. Create new CRM Account
            Map<String, Object> reqBody = new HashMap<>();
            reqBody.put("accountName", accountName.trim());
            if (StringUtils.hasText(email)) reqBody.put("email", email.trim());
            if (StringUtils.hasText(phone)) reqBody.put("phone", phone.trim());
            if (StringUtils.hasText(industry)) reqBody.put("industry", industry.trim());
            if (StringUtils.hasText(assignedTo)) {
                try {
                    reqBody.put("ownerUserId", UUID.fromString(assignedTo.trim()));
                } catch (IllegalArgumentException ignored) {}
            }

            RestClient.RequestBodySpec postSpec = restClient.post()
                    .uri(baseUrl + "/api/crm/accounts?companyId=" + companyId)
                    .header("X-Company-Id", companyId.toString())
                    .contentType(MediaType.APPLICATION_JSON);
            if (StringUtils.hasText(internalServiceToken)) {
                postSpec = postSpec.header("X-Service-Token", internalServiceToken);
            }
            ResponseEntity<Map> createResp = postSpec.body(reqBody).retrieve().toEntity(Map.class);
            Map<String, Object> createdData = extractDataMap(createResp.getBody());

            Map<String, Object> out = new HashMap<>();
            out.put("accountId", createdData.get("id"));
            out.put("accountName", createdData.getOrDefault("accountName", accountName.trim()));
            out.put("deduplicated", false);
            out.put("created", true);
            out.put("remotely", true);
            out.put("executedAt", LocalDateTime.now().toString());
            out.put("companyId", companyId);
            return NodeExecutionOutput.success(out);
        } catch (Exception ex) {
            log.warn("CRM Account action failed for company {}: {}", companyId, ex.getMessage());
            return NodeExecutionOutput.failure("Failed creating CRM Account: " + ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> findMatchingAccount(Map body, String accountName, String email) {
        if (body == null) return null;
        Object data = body.containsKey("data") ? body.get("data") : body;
        List<Map<String, Object>> items = null;
        if (data instanceof Map<?, ?> m && m.get("content") instanceof List<?> list) {
            items = (List<Map<String, Object>>) list;
        } else if (data instanceof List<?> list) {
            items = (List<Map<String, Object>>) list;
        }
        if (items == null) return null;
        for (Map<String, Object> item : items) {
            if (item == null) continue;
            String existingName = item.get("accountName") != null ? String.valueOf(item.get("accountName")).trim() : "";
            String existingEmail = item.get("email") != null ? String.valueOf(item.get("email")).trim() : "";
            if (accountName.trim().equalsIgnoreCase(existingName)
                    || (StringUtils.hasText(email) && email.trim().equalsIgnoreCase(existingEmail))) {
                return item;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractDataMap(Map body) {
        if (body == null) return Collections.emptyMap();
        Object data = body.get("data");
        if (data instanceof Map<?, ?> m) {
            return (Map<String, Object>) m;
        }
        return (Map<String, Object>) body;
    }

    private String resolveString(Map<String, Object> config, String key, Map<String, Object> fullCtx, String fallback) {
        Object raw = config.get(key);
        if (raw == null) {
            return fallback;
        }
        String resolved = expressionEvaluator.interpolateTemplate(String.valueOf(raw), fullCtx);
        return StringUtils.hasText(resolved) ? resolved : fallback;
    }
}
