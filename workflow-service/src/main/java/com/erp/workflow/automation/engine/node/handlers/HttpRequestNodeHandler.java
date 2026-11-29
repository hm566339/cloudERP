package com.erp.workflow.automation.engine.node.handlers;

import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.NodeExecutionContext;
import com.erp.workflow.automation.engine.node.NodeExecutionHandler;
import com.erp.workflow.automation.engine.node.NodeExecutionOutput;
import com.erp.workflow.automation.security.SsrfSafeHttpClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise SSRF-Protected Outbound HTTP Request Node Handler.
 * Executes outbound REST API calls with connect-time IP pinning and payload interpolation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HttpRequestNodeHandler implements NodeExecutionHandler {

    private final SsrfSafeHttpClient httpClient;
    private final RestrictedExpressionEvaluator expressionEvaluator;
    private final ObjectMapper objectMapper;

    @Override
    public String getNodeType() {
        return "connector:http";
    }

    @Override
    @SuppressWarnings("unchecked")
    public NodeExecutionOutput execute(NodeExecutionContext context, Map<String, Object> configuration, Map<String, Object> inputData) {
        if (configuration == null) {
            return NodeExecutionOutput.failure("Missing HTTP Request node configuration");
        }

        String rawUrl = String.valueOf(configuration.getOrDefault("url", ""));
        if (!StringUtils.hasText(rawUrl)) {
            return NodeExecutionOutput.failure("Target URL is required for HTTP Request node");
        }

        // Interpolate target URL template tokens e.g. https://api.com/items/{{ $trigger.id }}
        String resolvedUrl = expressionEvaluator.interpolateTemplate(rawUrl.trim(), context.getFullContext());

        String method = String.valueOf(configuration.getOrDefault("method", "GET")).toUpperCase().trim();

        // Build headers
        Map<String, String> headers = new HashMap<>();
        Object headersObj = configuration.get("headers");
        if (headersObj instanceof Map<?, ?> headerMap) {
            for (Map.Entry<?, ?> entry : headerMap.entrySet()) {
                String key = String.valueOf(entry.getKey());
                String val = expressionEvaluator.interpolateTemplate(String.valueOf(entry.getValue()), context.getFullContext());
                headers.put(key, val);
            }
        }

        // Build body
        String body = null;
        Object bodyObj = configuration.get("body");
        if (bodyObj != null && !method.equals("GET")) {
            if (bodyObj instanceof String bodyStr) {
                body = expressionEvaluator.interpolateTemplate(bodyStr, context.getFullContext());
            } else {
                try {
                    body = objectMapper.writeValueAsString(bodyObj);
                } catch (Exception e) {
                    body = String.valueOf(bodyObj);
                }
            }
        }

        int timeoutMs = 10000;
        if (configuration.containsKey("timeoutMs")) {
            try {
                timeoutMs = Integer.parseInt(String.valueOf(configuration.get("timeoutMs")));
            } catch (Exception ignored) {}
        }

        try {
            log.info("Executing SSRF-safe HTTP request | method={} | url={}", method, resolvedUrl);
            SsrfSafeHttpClient.SsrfHttpRequest request = SsrfSafeHttpClient.SsrfHttpRequest.builder()
                    .url(resolvedUrl)
                    .method(method)
                    .headers(headers)
                    .body(body)
                    .connectTimeoutMs(Math.min(timeoutMs, 10000))
                    .readTimeoutMs(Math.min(timeoutMs, 15000))
                    .build();

            SsrfSafeHttpClient.SsrfHttpResponse response = httpClient.execute(request);

            boolean is2xx = response.getStatusCode() >= 200 && response.getStatusCode() < 300;
            Map<String, Object> output = new HashMap<>();
            output.put("statusCode", response.getStatusCode());
            output.put("statusMessage", response.getStatusMessage());
            output.put("success", is2xx);

            // Attempt parsing response body as JSON
            String responseBody = response.getBody();
            if (StringUtils.hasText(responseBody)) {
                try {
                    Object parsedJson = objectMapper.readValue(responseBody, Object.class);
                    output.put("data", parsedJson);
                } catch (Exception e) {
                    output.put("data", responseBody);
                }
            } else {
                output.put("data", Map.of());
            }

            if (!is2xx) {
                output.put("warning", "HTTP request responded with non-2xx status: " + response.getStatusCode());
            }

            return NodeExecutionOutput.success(output);
        } catch (Exception ex) {
            log.error("HTTP request node failed for URL {}: {}", resolvedUrl, ex.getMessage());
            return NodeExecutionOutput.failure("HTTP Request failed: " + ex.getMessage());
        }
    }
}
