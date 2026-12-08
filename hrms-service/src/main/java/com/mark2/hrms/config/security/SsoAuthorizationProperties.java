package com.mark2.hrms.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.*;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "sso.authorization")
public class SsoAuthorizationProperties {

    private Map<String, List<String>> modules = new LinkedHashMap<>();
    private Map<String, List<String>> methodActions = defaultMethodActions();
    private Map<String, String> customActionSuffixes = defaultCustomActionSuffixes();
    private Map<String, Map<String, List<String>>> featureGroups = new LinkedHashMap<>();
    private boolean writeImpliesCreateUpdate = false;

    private static Map<String, List<String>> defaultMethodActions() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("GET", List.of("READ"));
        map.put("POST", List.of("CREATE", "WRITE"));
        map.put("PUT", List.of("UPDATE", "WRITE"));
        map.put("PATCH", List.of("UPDATE", "WRITE"));
        map.put("DELETE", List.of("DELETE"));
        return map;
    }

    private static Map<String, String> defaultCustomActionSuffixes() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("/submit", "SUBMIT_APPROVAL");
        map.put("/post-run", "POST");
        map.put("/calculate", "UPDATE");
        map.put("/rollup", "UPDATE");
        map.put("/approve", "APPROVE");
        map.put("/reject", "REJECT");
        map.put("/cancel", "CANCEL");
        map.put("/finalize", "APPROVE");
        map.put("/post", "POST");
        map.put("/reverse", "REVERSE");
        map.put("/close", "CLOSE");
        map.put("/confirm", "CONFIRM");
        map.put("/verify", "UPDATE");
        map.put("/withdraw-consent", "UPDATE");
        map.put("/export", "EXPORT");
        map.put("/summary", "READ");
        return map;
    }

    public List<String> actionsForMethod(String method) {
        if (method == null) return List.of();
        List<String> actions = methodActions.get(method.toUpperCase(Locale.ROOT));
        return actions != null ? actions : List.of();
    }

    public String actionForSuffix(String uri) {
        if (uri == null) return null;
        String cleanUri = uri;
        int q = cleanUri.indexOf('?');
        if (q >= 0) cleanUri = cleanUri.substring(0, q);
        int f = cleanUri.indexOf('#');
        if (f >= 0) cleanUri = cleanUri.substring(0, f);
        while (cleanUri.length() > 1 && cleanUri.endsWith("/")) {
            cleanUri = cleanUri.substring(0, cleanUri.length() - 1);
        }
        String lower = cleanUri.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : customActionSuffixes.entrySet()) {
            String suffix = entry.getKey().toLowerCase(Locale.ROOT);
            boolean matched = ("/export".equals(suffix) || "/post-run".equals(suffix))
                    ? (lower.endsWith(suffix) || lower.contains(suffix + "/"))
                    : lower.endsWith(suffix);
            if (matched) return entry.getValue();
        }
        return null;
    }

    public Map<String, List<String>> getFeatureGroupPermissions(String featureCode) {
        if (featureGroups == null || featureCode == null || featureCode.isBlank()) {
            return Map.of();
        }
        String target = featureCode.trim().toUpperCase(Locale.ROOT);
        for (Map.Entry<String, Map<String, List<String>>> entry : featureGroups.entrySet()) {
            if (entry.getKey() != null && target.equals(entry.getKey().trim().toUpperCase(Locale.ROOT))) {
                return entry.getValue() != null ? entry.getValue() : Map.of();
            }
        }
        return Map.of();
    }
}
