package com.mark2.hrms.config.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
public class FeatureGroupPermissionResolver {

    private final SsoAuthorizationProperties properties;

    public record ModuleAction(String module, String action) {}

    public Set<ModuleAction> effectivePermissions(AuthenticatedUser user,
                                                  Collection<? extends GrantedAuthority> authorities) {
        Set<ModuleAction> effective = new LinkedHashSet<>();

        if (user != null) {
            for (SsoTokenVerifyResponse.SsoPermission p : user.activeAndAllowedPermissions()) {
                String act = SsoAuthorities.normalize(p.getAction());
                if (act == null) continue;
                String mod = SsoAuthorities.normalize(p.getModuleName());
                if (mod != null) effective.add(new ModuleAction(mod, act));
                String feat = SsoAuthorities.normalize(p.getFeatureCode());
                if (feat != null) effective.add(new ModuleAction(feat, act));
            }
        }

        if (authorities != null) {
            for (GrantedAuthority auth : authorities) {
                if (auth == null || auth.getAuthority() == null) continue;
                String val = auth.getAuthority().trim().toUpperCase(Locale.ROOT);
                parsePrefixedAuthority(val, "MODULE_", effective);
                parsePrefixedAuthority(val, "FEATURE_", effective);
            }
        }

        for (String groupCode : activeGroupFeatures(user, authorities)) {
            Map<String, List<String>> moduleMap = properties.getFeatureGroupPermissions(groupCode);
            for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
                String mod = SsoAuthorities.normalize(entry.getKey());
                if (mod == null || entry.getValue() == null) continue;
                for (String action : entry.getValue()) {
                    String act = SsoAuthorities.normalize(action);
                    if (act != null) effective.add(new ModuleAction(mod, act));
                }
            }
        }

        return effective;
    }

    private void parsePrefixedAuthority(String val, String prefix, Set<ModuleAction> effective) {
        if (!val.startsWith(prefix)) return;
        int idx = val.indexOf("_ACTION_");
        if (idx <= prefix.length()) return;
        String mod = val.substring(prefix.length(), idx);
        String act = val.substring(idx + "_ACTION_".length());
        if (!mod.isBlank() && !act.isBlank()) {
            effective.add(new ModuleAction(mod, act));
        }
    }

    private Set<String> activeGroupFeatures(AuthenticatedUser user, Collection<? extends GrantedAuthority> authorities) {
        Set<String> active = new LinkedHashSet<>();
        if (user != null) {
            if (user.getActiveFeatures() != null) {
                user.getActiveFeatures().stream()
                        .map(SsoAuthorities::normalize)
                        .filter(Objects::nonNull)
                        .forEach(active::add);
            }
            for (SsoTokenVerifyResponse.SsoPermission p : user.activeAndAllowedPermissions()) {
                String feat = SsoAuthorities.normalize(p.getFeatureCode());
                if (feat != null) active.add(feat);
            }
        }
        if (authorities != null) {
            for (GrantedAuthority auth : authorities) {
                if (auth == null || auth.getAuthority() == null) continue;
                String val = auth.getAuthority().trim().toUpperCase(Locale.ROOT);
                if (val.startsWith("FEATURE_") && !val.contains("_ACTION_")) {
                    String code = val.substring("FEATURE_".length());
                    if (!code.isBlank()) active.add(code);
                }
            }
        }
        return active;
    }
}
