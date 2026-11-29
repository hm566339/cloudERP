package com.erp.workflow.automation.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Enterprise sensitive data redaction utility.
 * Recursively redacts credentials, secrets, tokens, and authorization fields
 * from execution payloads, logs, debugger broadcasts, and audit details.
 */
@Component
@Slf4j
public class SensitiveDataMasker {

    private static final String REDACTED_VALUE = "********";

    private static final Set<String> SENSITIVE_KEY_NAMES = Set.of(
            "password",
            "secret",
            "secrettoken",
            "secret_token",
            "token",
            "accesstoken",
            "access_token",
            "refreshtoken",
            "refresh_token",
            "authorization",
            "apikey",
            "api_key",
            "x-api-key",
            "keyreference",
            "key_reference",
            "privatekey",
            "private_key",
            "clientsecret",
            "client_secret",
            "credentials",
            "bearer",
            "creditcard",
            "credit_card",
            "cardnumber",
            "card_number",
            "cvv",
            "cvc",
            "ssn"
    );

    private static final Pattern SENSITIVE_KEY_PATTERN = Pattern.compile(
            ".*(password|secret|token|apikey|api_key|private_?key|auth|bearer|cvv|cvc|credit_?card|key_?reference).*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AUTH_HEADER_PATTERN = Pattern.compile(
            "(Bearer\\s+)[A-Za-z0-9-_=.]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern KEY_VALUE_SENSITIVE_PATTERN = Pattern.compile(
            "(?i)\\b(password|secret|token|apikey|api_key|private_?key|auth|bearer|client_secret)\\s*([:=])\\s*([^\\s,;\"']+)"
    );

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * Checks if a field name is considered sensitive.
     */
    public boolean isSensitiveKey(String key) {
        if (!StringUtils.hasText(key)) {
            return false;
        }
        String normalized = key.toLowerCase(Locale.ROOT).replaceAll("[-_\\s]", "");
        if (SENSITIVE_KEY_NAMES.contains(normalized)) {
            return true;
        }
        return SENSITIVE_KEY_PATTERN.matcher(key).matches();
    }

    /**
     * Recursively masks sensitive fields in a Map.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> maskMap(Map<String, Object> map) {
        if (map == null) {
            return Collections.emptyMap();
        }
        Map<String, Object> masked = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof Map) {
                masked.put(key, maskMap((Map<String, Object>) value));
            } else if (value instanceof List) {
                masked.put(key, maskList((List<Object>) value));
            } else if (isSensitiveKey(key)) {
                masked.put(key, REDACTED_VALUE);
            } else if (value instanceof String strVal) {
                masked.put(key, maskStringValue(strVal));
            } else {
                masked.put(key, value);
            }
        }
        return masked;
    }

    /**
     * Recursively masks sensitive elements in a List.
     */
    @SuppressWarnings("unchecked")
    public List<Object> maskList(List<Object> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        List<Object> masked = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item instanceof Map) {
                masked.add(maskMap((Map<String, Object>) item));
            } else if (item instanceof List) {
                masked.add(maskList((List<Object>) item));
            } else if (item instanceof String strVal) {
                masked.add(maskStringValue(strVal));
            } else {
                masked.add(item);
            }
        }
        return masked;
    }

    /**
     * Masks sensitive tokens inside string representations (e.g. Authorization header values or JSON strings).
     */
    public String maskStringValue(String str) {
        if (!StringUtils.hasText(str)) {
            return str;
        }
        // Mask Bearer tokens
        String result = AUTH_HEADER_PATTERN.matcher(str).replaceAll("$1" + REDACTED_VALUE);

        // Mask key-value patterns in plain text (e.g. privateKey: ..., password=...)
        result = KEY_VALUE_SENSITIVE_PATTERN.matcher(result).replaceAll("$1$2 " + REDACTED_VALUE);

        // If string is JSON, parse and mask
        if ((result.startsWith("{") && result.endsWith("}")) || (result.startsWith("[") && result.endsWith("]"))) {
            try {
                JsonNode node = OBJECT_MAPPER.readTree(result);
                maskJsonNode(node);
                return OBJECT_MAPPER.writeValueAsString(node);
            } catch (Exception ignored) {
                // Not valid JSON, keep regex masked result
            }
        }
        return result;
    }

    /**
     * Recursively masks a Jackson JsonNode in-place.
     */
    public void maskJsonNode(JsonNode node) {
        if (node == null) return;

        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            List<String> fieldNames = new ArrayList<>();
            objectNode.fieldNames().forEachRemaining(fieldNames::add);

            for (String fieldName : fieldNames) {
                if (isSensitiveKey(fieldName)) {
                    objectNode.set(fieldName, new TextNode(REDACTED_VALUE));
                } else {
                    maskJsonNode(objectNode.get(fieldName));
                }
            }
        } else if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (int i = 0; i < arrayNode.size(); i++) {
                maskJsonNode(arrayNode.get(i));
            }
        }
    }
}
