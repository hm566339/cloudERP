package com.erp.auth_service.utility;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Shared baseline CORE permissions automatically included for all active roles
 * and company members (basic dashboard/profile/appearance access, notifications,
 * and internal company chat).
 */
public final class BaselineCorePermissions {

    public static final List<String> CODES = List.of(
            "DASHBOARD:READ",
            "ORGANIZATION_APPEARANCE:READ",
            "PROFILE:READ",
            "PROFILE:UPDATE",
            "NOTIFICATIONS:READ",
            "NOTIFICATIONS:WRITE",
            "NOTIFICATIONS:UPDATE",
            "COMMUNICATION_CHAT:READ",
            "COMMUNICATION_CHAT:CREATE",
            "COMMUNICATION_CHAT:WRITE",
            "COMMUNICATION_CHAT:SEND"
    );

    public static final Set<String> CODE_SET = Set.copyOf(CODES);

    private BaselineCorePermissions() {
    }

    public static boolean isBaseline(String permissionCode) {
        return permissionCode != null && CODE_SET.contains(permissionCode.trim().toUpperCase(Locale.ROOT));
    }

    public static List<String> ensureIncluded(Collection<String> permissionCodes) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        if (permissionCodes != null) {
            for (String code : permissionCodes) {
                if (code != null && !code.isBlank()) {
                    merged.add(code.trim().toUpperCase(Locale.ROOT));
                }
            }
        }
        merged.addAll(CODES);
        return new ArrayList<>(merged);
    }

    public static void ensureGranted(Set<String> targetCodes) {
        if (targetCodes != null) {
            targetCodes.addAll(CODES);
        }
    }
}
