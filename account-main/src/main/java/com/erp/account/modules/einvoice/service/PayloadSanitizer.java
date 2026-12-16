package com.erp.account.modules.einvoice.service;

import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility for redacting sensitive authentication tokens, passwords, client secrets,
 * and session keys from logs, HTTP payloads, and database audit entries.
 */
public final class PayloadSanitizer {

    private static final Pattern SENSITIVE_JSON_FIELD_PATTERN = Pattern.compile(
            "\"(otp|password|irpApiPassword|irp_api_password|client_secret|clientSecret|portalPassword|portal_password|auth_token|authToken|access_token|accessToken|x-auth-token|access-token|authorization|token|sek|app_key|appKey|sek_key|sekKey)\"\\s*:\\s*\"([^\"]*)\"",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AUTH_HEADER_PATTERN = Pattern.compile(
            "((?:Authorization|X-Auth-Token|Access-Token)\\s*:\\s*(?:Bearer\\s+|Basic\\s+|Token\\s+)?)([^\\r\\n,;]+)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BEARER_TOKEN_PATTERN = Pattern.compile(
            "(Bearer\\s+|Basic\\s+|Token\\s+)[a-zA-Z0-9_\\-\\.~+/]+=*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern URL_CREDENTIAL_PATTERN = Pattern.compile(
            "([?&](?:client_secret|password|irpApiPassword|irp_api_password|portalPassword|authToken|access_token|token|otp)=)([^&\\s]+)",
            Pattern.CASE_INSENSITIVE
    );

    private PayloadSanitizer() {
        // Utility class
    }

    /**
     * Masks sensitive tokens and secrets in JSON payloads (including nested objects/arrays),
     * HTTP headers, URLs, or exception/log messages.
     *
     * @param payload raw text or JSON string
     * @return redacted string with secrets replaced with "********"
     */
    public static String sanitize(String payload) {
        if (!StringUtils.hasText(payload)) {
            return payload;
        }

        // 1. Sanitize JSON fields (works recursively across nested objects and arrays)
        Matcher jsonMatcher = SENSITIVE_JSON_FIELD_PATTERN.matcher(payload);
        StringBuffer sb = new StringBuffer();
        while (jsonMatcher.find()) {
            String fieldName = jsonMatcher.group(1);
            jsonMatcher.appendReplacement(sb, Matcher.quoteReplacement("\"" + fieldName + "\": \"********\""));
        }
        jsonMatcher.appendTail(sb);
        String result = sb.toString();

        // 2. Sanitize HTTP headers (Authorization, X-Auth-Token, Access-Token)
        result = AUTH_HEADER_PATTERN.matcher(result).replaceAll("$1********");

        // 3. Sanitize Bearer/Basic/Token schemes
        result = BEARER_TOKEN_PATTERN.matcher(result).replaceAll("$1********");

        // 4. Sanitize URL query parameters
        result = URL_CREDENTIAL_PATTERN.matcher(result).replaceAll("$1********");

        return result;
    }
}
