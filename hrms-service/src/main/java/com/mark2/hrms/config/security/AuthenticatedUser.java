package com.mark2.hrms.config.security;

import lombok.Builder;
import lombok.Getter;

import java.security.Principal;
import java.util.*;

@Getter
@Builder
public class AuthenticatedUser implements Principal {

    private final UUID userId;
    private final String username;
    private final String companyCode;
    private final UUID companyId;
    private final UUID organizationId;
    private final String organizationCode;
    private final String accessMode;
    private final String fullName;
    private final List<String> roles;
    private final Set<String> activeFeatures;
    private final List<SsoTokenVerifyResponse.SsoPermission> permissions;

    public static AuthenticatedUser from(SsoTokenVerifyResponse verifyResponse) {
        if (verifyResponse == null || verifyResponse.getUser() == null) {
            return null;
        }
        SsoTokenVerifyResponse.SsoUser user = verifyResponse.getUser();

        List<String> roles = new ArrayList<>();
        if (user.getRole() != null) {
            for (SsoTokenVerifyResponse.SsoRole role : user.getRole()) {
                if (role != null && role.isStatus() && role.getName() != null && !role.getName().isBlank()) {
                    roles.add(role.getName().trim());
                }
            }
        }

        Set<String> features = new LinkedHashSet<>();
        addFeatures(features, user.getFeatures());
        addFeatures(features, verifyResponse.getFeatures());

        List<SsoTokenVerifyResponse.SsoPermission> permissions = new ArrayList<>();
        if (user.getPermissions() != null) {
            permissions.addAll(user.getPermissions());
        }
        if (verifyResponse.getPermissions() != null) {
            permissions.addAll(verifyResponse.getPermissions());
        }

        return AuthenticatedUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .companyCode(user.getCompanyCode())
                .companyId(user.getCompanyId())
                .organizationId(user.getOrganizationId())
                .organizationCode(user.getOrganizationCode())
                .accessMode(user.getAccessMode())
                .fullName(user.getFullName())
                .roles(roles)
                .activeFeatures(features)
                .permissions(permissions)
                .build();
    }

    private static void addFeatures(Set<String> target, List<SsoTokenVerifyResponse.SsoFeature> list) {
        if (list == null) return;
        for (SsoTokenVerifyResponse.SsoFeature f : list) {
            if (f != null && f.getFeatureCode() != null && !f.getFeatureCode().isBlank()) {
                target.add(f.getFeatureCode().trim().toUpperCase(Locale.ROOT));
            }
        }
    }

    public boolean hasActiveRole(String roleName) {
        if (roleName == null || roles == null) return false;
        return roles.stream().anyMatch(r -> r.equalsIgnoreCase(roleName) || ("ROLE_" + r).equalsIgnoreCase(roleName));
    }

    public boolean isSystemAdmin() {
        return hasActiveRole("SYSTEM_ADMIN") || hasActiveRole("ROLE_SYSTEM_ADMIN");
    }

    public List<SsoTokenVerifyResponse.SsoPermission> activeAndAllowedPermissions() {
        if (permissions == null) return List.of();
        return permissions.stream()
                .filter(p -> p != null && Boolean.TRUE.equals(p.getActive()) && Boolean.TRUE.equals(p.getAllowed()))
                .toList();
    }

    public int activeAndAllowedPermissionCount() {
        return activeAndAllowedPermissions().size();
    }

    public boolean hasPermission(String moduleOrFeature, String action) {
        if (moduleOrFeature == null || action == null) return false;
        String targetMod = moduleOrFeature.trim().toUpperCase(Locale.ROOT);
        String targetAct = action.trim().toUpperCase(Locale.ROOT);
        for (SsoTokenVerifyResponse.SsoPermission p : activeAndAllowedPermissions()) {
            String act = p.getAction() == null ? "" : p.getAction().trim().toUpperCase(Locale.ROOT);
            if (!targetAct.equals(act)) continue;
            String mod = p.getModuleName() == null ? "" : p.getModuleName().trim().toUpperCase(Locale.ROOT);
            String feat = p.getFeatureCode() == null ? "" : p.getFeatureCode().trim().toUpperCase(Locale.ROOT);
            if (targetMod.equals(mod) || targetMod.equals(feat)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String getName() {
        return username;
    }
}
