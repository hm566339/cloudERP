package com.erp.workflow.integration.account;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Internal client to fetch live GST compliance summary metrics (GSTR-1, GSTR-3B, ITC, GSTR-2B)
 * from account-main for scheduled and event-driven GST workflows.
 */
@Component
@Slf4j
public class GstComplianceContextClient {

    private final ObjectMapper objectMapper;
    private RestClient restClient;

    @Value("${account.service.base-url:http://localhost:8081}")
    private String accountServiceBaseUrl;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    public GstComplianceContextClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.restClient = RestClient.builder()
                .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory())
                .build();
    }

    public void setRestClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public void setAccountServiceBaseUrl(String accountServiceBaseUrl) {
        this.accountServiceBaseUrl = accountServiceBaseUrl;
    }

    public void setInternalServiceToken(String internalServiceToken) {
        this.internalServiceToken = internalServiceToken;
    }

    /**
     * Fetches GST compliance summary from account-main, falling back to safe default metrics
     * if account-main is temporarily unreachable.
     */
    public Map<String, Object> fetchComplianceSummary(UUID companyId) {
        Map<String, Object> fallback = buildDefaultContext(companyId);
        if (companyId == null || !StringUtils.hasText(accountServiceBaseUrl)) {
            return fallback;
        }

        try {
            String url = accountServiceBaseUrl.replaceAll("/+$", "")
                    + "/api/account/internal/gst/compliance-summary";

            RestClient.RequestHeadersSpec<?> req = restClient.get()
                    .uri(url)
                    .header("X-Company-Id", companyId.toString());

            if (StringUtils.hasText(internalServiceToken)) {
                req = req.header("X-Internal-Service-Token", internalServiceToken.trim());
            }

            ResponseEntity<String> response = req.retrieve().toEntity(String.class);
            if (response.getStatusCode().is2xxSuccessful() && StringUtils.hasText(response.getBody())) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode dataNode = root.has("data") ? root.get("data") : root;
                if (dataNode != null && dataNode.isObject()) {
                    Map<String, Object> parsed = objectMapper.convertValue(
                            dataNode, new TypeReference<Map<String, Object>>() {});
                    fallback.putAll(parsed);
                    fallback.put("gstContextSource", "account-main");
                    return fallback;
                }
            }
        } catch (Exception ex) {
            log.warn("Unable to fetch live GST compliance summary from account-main for company {}: {}",
                    companyId, ex.getMessage());
        }
        return fallback;
    }

    private Map<String, Object> buildDefaultContext(UUID companyId) {
        YearMonth currentMonth = YearMonth.now();
        LocalDate fromDate = currentMonth.atDay(1);
        LocalDate toDate = currentMonth.atEndOfMonth();

        Map<String, Object> ctx = new LinkedHashMap<>();
        if (companyId != null) {
            ctx.put("companyId", companyId.toString());
        }
        ctx.put("gstPeriod", currentMonth.toString());
        ctx.put("periodFrom", fromDate.toString());
        ctx.put("periodTo", toDate.toString());
        ctx.put("taxableAmount", BigDecimal.ZERO);
        ctx.put("outputGst", BigDecimal.ZERO);
        ctx.put("availableItc", BigDecimal.ZERO);
        ctx.put("netGstPayable", BigDecimal.ZERO);
        ctx.put("gstr1Ready", false);
        ctx.put("gstr3bReady", false);
        ctx.put("latestGstr2bStatus", "PENDING");
        ctx.put("gstContextSource", "fallback-defaults");
        return ctx;
    }
}
