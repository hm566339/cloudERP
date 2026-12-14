package com.mark2.hrms.config.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

public final class SsoAuthorities {

    public static final String SYSTEM_ADMIN_ROLE = "ROLE_SYSTEM_ADMIN";
    public static final String SYSTEM_SERVICE_ROLE = "ROLE_SYSTEM_SERVICE";

    private SsoAuthorities() {}

    public static List<GrantedAuthority> from(SsoTokenVerifyResponse verifyResponse) {
        if (verifyResponse == null || verifyResponse.getUser() == null) {
            return Collections.emptyList();
        }
        SsoTokenVerifyResponse.SsoUser user = verifyResponse.getUser();
        Set<String> authorities = new LinkedHashSet<>();

        if (user.getRole() != null) {
            for (SsoTokenVerifyResponse.SsoRole role : user.getRole()) {
                if (role != null && role.isStatus() && hasText(role.getName())) {
                    authorities.add("ROLE_" + normalize(role.getName()));
                }
            }
        }
        if (verifyResponse.getCurrentCompany() != null && verifyResponse.getCurrentCompany().getMembership() != null) {
            SsoTokenVerifyResponse.SsoMembership m = verifyResponse.getCurrentCompany().getMembership();
            if (m.getRole() != null && m.getRole().isStatus() && hasText(m.getRole().getName())) {
                authorities.add("ROLE_" + normalize(m.getRole().getName()));
            }
            if (m.getRoles() != null) {
                for (SsoTokenVerifyResponse.SsoRole role : m.getRoles()) {
                    if (role != null && role.isStatus() && hasText(role.getName())) {
                        authorities.add("ROLE_" + normalize(role.getName()));
                    }
                }
            }
        }

        List<SsoTokenVerifyResponse.SsoFeature> features = new ArrayList<>();
        if (user.getFeatures() != null) features.addAll(user.getFeatures());
        if (verifyResponse.getFeatures() != null) features.addAll(verifyResponse.getFeatures());
        if (verifyResponse.getCurrentCompany() != null && verifyResponse.getCurrentCompany().getModules() != null) {
            for (SsoTokenVerifyResponse.SsoModule mod : verifyResponse.getCurrentCompany().getModules()) {
                if (mod != null && !Boolean.FALSE.equals(mod.getActive()) && mod.getFeatures() != null) {
                    features.addAll(mod.getFeatures());
                }
            }
        }
        for (SsoTokenVerifyResponse.SsoFeature feature : features) {
            if (feature == null) continue;
            String code = hasText(feature.getFeatureCode()) ? feature.getFeatureCode() : feature.getCode();
            if (hasText(code)) {
                authorities.add("FEATURE_" + normalize(code));
            }
        }

        List<SsoTokenVerifyResponse.SsoPermission> permissions = new ArrayList<>();
        if (user.getPermissions() != null) permissions.addAll(user.getPermissions());
        if (verifyResponse.getPermissions() != null) permissions.addAll(verifyResponse.getPermissions());
        for (SsoTokenVerifyResponse.SsoFeature feature : features) {
            if (feature != null && feature.getPermissions() != null) {
                permissions.addAll(feature.getPermissions());
            }
        }
        for (SsoTokenVerifyResponse.SsoPermission p : permissions) {
            if (p == null || !Boolean.TRUE.equals(p.getActive()) || !Boolean.TRUE.equals(p.getAllowed())) {
                continue;
            }
            String action = normalize(p.getAction());
            if (action == null) continue;

            String module = normalize(p.getModuleName());
            if (module != null) {
                authorities.add("MODULE_" + module + "_ACTION_" + action);
            }
            String feature = normalize(p.getFeatureCode());
            if (feature != null) {
                authorities.add("FEATURE_" + feature + "_ACTION_" + action);
            }
            String permCode = normalize(p.getPermissionCode());
            if (permCode != null) {
                authorities.add("PERMISSION_" + permCode);
            }
        }

        return authorities.stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }

    public static boolean isSystemAdmin(Collection<? extends GrantedAuthority> authorities) {
        if (authorities == null) return false;
        return authorities.stream().anyMatch(a ->
                SYSTEM_ADMIN_ROLE.equalsIgnoreCase(a.getAuthority()) ||
                "SYSTEM_ADMIN".equalsIgnoreCase(a.getAuthority()));
    }

    public static boolean isSystemService(Collection<? extends GrantedAuthority> authorities) {
        if (authorities == null) return false;
        return authorities.stream().anyMatch(a ->
                SYSTEM_SERVICE_ROLE.equalsIgnoreCase(a.getAuthority()) ||
                "SYSTEM_SERVICE".equalsIgnoreCase(a.getAuthority()));
    }

    public static boolean hasModuleAction(Collection<? extends GrantedAuthority> authorities, String module, String action) {
        if (authorities == null || !hasText(module) || !hasText(action)) return false;
        String expected = "MODULE_" + normalize(module) + "_ACTION_" + normalize(action);
        return authorities.stream().anyMatch(a -> expected.equalsIgnoreCase(a.getAuthority()));
    }

    public static boolean hasFeatureAction(Collection<? extends GrantedAuthority> authorities, String feature, String action) {
        if (authorities == null || !hasText(feature) || !hasText(action)) return false;
        String expected = "FEATURE_" + normalize(feature) + "_ACTION_" + normalize(action);
        return authorities.stream().anyMatch(a -> expected.equalsIgnoreCase(a.getAuthority()));
    }

    public static String normalize(String val) {
        return hasText(val) ? val.trim().toUpperCase(Locale.ROOT) : null;
    }

    private static boolean hasText(String val) {
        return val != null && !val.isBlank();
    }

    private static final class Collectors {
        static <T> java.util.stream.Collector<T, ?, List<T>> toList() {
            return java.util.stream.Collectors.toList();
        }
    }
}
