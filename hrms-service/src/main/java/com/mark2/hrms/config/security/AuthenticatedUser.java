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
    private final String empId;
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
        SsoTokenVerifyResponse.SsoOrganization org = verifyResponse.getOrganization();
        SsoTokenVerifyResponse.SsoCompany company = verifyResponse.getCurrentCompany();

        Set<String> roleSet = new LinkedHashSet<>();
        addRoles(roleSet, user.getRole());
        if (company != null && company.getMembership() != null) {
            if (company.getMembership().getRole() != null) {
                addRoles(roleSet, List.of(company.getMembership().getRole()));
            }
            addRoles(roleSet, company.getMembership().getRoles());
        }
        List<String> roles = new ArrayList<>(roleSet);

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
        if (company != null && company.getModules() != null) {
            for (SsoTokenVerifyResponse.SsoModule mod : company.getModules()) {
                if (mod == null || Boolean.FALSE.equals(mod.getActive()) || mod.getFeatures() == null) {
                    continue;
                }
                addFeatures(features, mod.getFeatures());
                for (SsoTokenVerifyResponse.SsoFeature feat : mod.getFeatures()) {
                    if (feat != null && feat.getPermissions() != null) {
                        permissions.addAll(feat.getPermissions());
                    }
                }
            }
        }

        UUID resolvedCompanyId = user.getCompanyId() != null
                ? user.getCompanyId()
                : (company != null ? company.getId() : null);
        String resolvedCompanyCode = user.getCompanyCode() != null
                ? user.getCompanyCode()
                : (company != null ? company.getCode() : null);
        UUID resolvedOrgId = user.getOrganizationId() != null
                ? user.getOrganizationId()
                : (org != null ? org.getId() : null);
        String resolvedOrgCode = user.getOrganizationCode() != null
                ? user.getOrganizationCode()
                : (org != null ? org.getCode() : null);
        String resolvedAccessMode = user.getAccessMode() != null
                ? user.getAccessMode()
                : (org != null ? org.getAccessMode() : null);

        return AuthenticatedUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .empId(user.getEmpId())
                .companyCode(resolvedCompanyCode)
                .companyId(resolvedCompanyId)
                .organizationId(resolvedOrgId)
                .organizationCode(resolvedOrgCode)
                .accessMode(resolvedAccessMode)
                .fullName(user.getFullName())
                .roles(roles)
                .activeFeatures(features)
                .permissions(permissions)
                .build();
    }

    private static void addRoles(Set<String> target, List<SsoTokenVerifyResponse.SsoRole> list) {
        if (list == null) return;
        for (SsoTokenVerifyResponse.SsoRole role : list) {
            if (role != null && role.isStatus() && role.getName() != null && !role.getName().isBlank()) {
                target.add(role.getName().trim());
            }
        }
    }

    private static void addFeatures(Set<String> target, List<SsoTokenVerifyResponse.SsoFeature> list) {
        if (list == null) return;
        for (SsoTokenVerifyResponse.SsoFeature f : list) {
            if (f == null) continue;
            String code = f.getFeatureCode() != null ? f.getFeatureCode() : f.getCode();
            if (code != null && !code.isBlank()) {
                target.add(code.trim().toUpperCase(Locale.ROOT));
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
