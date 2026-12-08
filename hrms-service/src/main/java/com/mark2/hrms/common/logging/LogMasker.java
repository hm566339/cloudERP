package com.mark2.hrms.common.logging;

import java.util.regex.Pattern;

public final class LogMasker {

    private static final Pattern BEARER_PATTERN =
            Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9\\-_=]+\\.[A-Za-z0-9\\-_=]+\\.?[A-Za-z0-9\\-_.+/=]*");
    private static final Pattern PAN_PATTERN =
            Pattern.compile("\\b([A-Z]{5})([0-9]{4})([A-Z])\\b");
    private static final Pattern SENSITIVE_KV_PATTERN =
            Pattern.compile("(?i)(\"?(?:pan|panEncrypted|bankAccount|bankAccountEncrypted|ifsc|bankIfsc|aadhaar|embedding|embeddingEncrypted|deviceSecret|deviceSecretEncrypted|apiKey|apiKeyEncrypted|password|secret|x-service-token|x-workflow-secret|authorization)\"?\\s*[:=]\\s*\"?)([^\"\\s,;\\}]+)(\"?)");

    private LogMasker() {}

    public static String mask(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String masked = BEARER_PATTERN.matcher(input).replaceAll("Bearer ***MASKED***");
        masked = SENSITIVE_KV_PATTERN.matcher(masked).replaceAll("$1***MASKED***$3");
        masked = PAN_PATTERN.matcher(masked).replaceAll("*****$2*");
        return masked;
    }

    public static String maskTail(String value, int visibleTail) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        if (value.length() <= visibleTail) {
            return "*".repeat(value.length());
        }
        return "*".repeat(value.length() - visibleTail) + value.substring(value.length() - visibleTail);
    }
}
