package com.erp.workflow.security;

import com.erp.workflow.security.authorization.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class SecurityUtils {

    public static final Set<String> PARENT_AUTHORITY_ROLES = Set.of(
            "OWNER", "SUPER_ADMIN", "COMPANY_ADMIN", "ADMIN"
    );

    private static final Map<String, List<String>> STANDARD_ROLE_CHILDREN = Map.of(
            "SALES_HEAD", List.of("SALES_MANAGER"),
            "SALES_MANAGER", List.of("SALES_EXECUTIVE"),
            "FINANCE_HEAD", List.of("FINANCE_MANAGER"),
            "CFO", List.of("FINANCE_MANAGER"),
            "FINANCE_MANAGER", List.of("ACCOUNTANT"),
            "PURCHASE_HEAD", List.of("PURCHASE_MANAGER"),
            "PURCHASE_MANAGER", List.of("PURCHASE_EXECUTIVE")
    );

    private SecurityUtils() {}

    public static Optional<AuthenticatedUser> getAuthenticatedUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser) {
            return Optional.of((AuthenticatedUser) auth.getPrincipal());
        }
        return Optional.empty();
    }

    public static Optional<UserPrincipal> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            if (auth.getPrincipal() instanceof UserPrincipal) {
                return Optional.of((UserPrincipal) auth.getPrincipal());
            }
            if (auth.getPrincipal() instanceof AuthenticatedUser user) {
                UUID compId = CurrentUserContext.getCompanyId() != null
                        ? CurrentUserContext.getCompanyId()
                        : user.getCompanyId();
                return Optional.of(UserPrincipal.builder()
                        .userId(user.getUserId())
                        .companyId(compId)
                        .username(user.getUsername())
                        .roles(user.getRoles())
                        .build());
            }
        }
        return Optional.empty();
    }

    public static Optional<UUID> getCurrentUserId() {
        if (CurrentUserContext.getUserId() != null) {
            return Optional.of(CurrentUserContext.getUserId());
        }
        Optional<AuthenticatedUser> authUser = getAuthenticatedUser();
        if (authUser.isPresent()) {
            return Optional.ofNullable(authUser.get().getUserId());
        }
        return getCurrentUser().map(UserPrincipal::getUserId);
    }

    public static Optional<UUID> getCurrentCompanyId() {
        if (CurrentUserContext.getCompanyId() != null) {
            return Optional.of(CurrentUserContext.getCompanyId());
        }
        Optional<AuthenticatedUser> authUser = getAuthenticatedUser();
        if (authUser.isPresent()) {
            return Optional.ofNullable(authUser.get().getCompanyId());
        }
        return getCurrentUser().map(UserPrincipal::getCompanyId);
    }

    public static Optional<UUID> getCurrentOrganizationId() {
        if (CurrentUserContext.getOrganizationId() != null) {
            return Optional.of(CurrentUserContext.getOrganizationId());
        }
        return getAuthenticatedUser().map(AuthenticatedUser::getOrganizationId);
    }

    public static String getCurrentUsername() {
        if (CurrentUserContext.getUsername() != null && !CurrentUserContext.getUsername().isBlank()) {
            return CurrentUserContext.getUsername();
        }
        Optional<AuthenticatedUser> authUser = getAuthenticatedUser();
        if (authUser.isPresent() && authUser.get().getUsername() != null) {
            return authUser.get().getUsername();
        }
        return getCurrentUser().map(UserPrincipal::getUsername).orElse("system");
    }

    public static List<String> getCurrentRoles() {
        Optional<AuthenticatedUser> authUser = getAuthenticatedUser();
        if (authUser.isPresent() && authUser.get().getRoles() != null) {
            return authUser.get().getRoles();
        }
        return getCurrentUser().map(UserPrincipal::getRoles).orElse(Collections.emptyList());
    }

    public static boolean isSystemAdmin() {
        return CurrentUserContext.isSystemAdmin() || hasRole("SYSTEM_ADMIN");
    }

    public static boolean hasRole(String role) {
        if (role == null) {
            return false;
        }
        String cleanRole = role.startsWith("ROLE_") ? role.substring(5) : role;
        Optional<AuthenticatedUser> authUser = getAuthenticatedUser();
        if (authUser.isPresent()) {
            return authUser.get().hasActiveRole(cleanRole);
        }
        List<String> roles = getCurrentRoles();
        return roles.stream().anyMatch(r -> {
            String cr = r.startsWith("ROLE_") ? r.substring(5) : r;
            return cleanRole.equalsIgnoreCase(cr);
        });
    }

    public static boolean isParentAuthorityRole() {
        return isParentAuthorityRole(getCurrentRoles());
    }

    public static boolean isParentAuthorityRole(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        return roles.stream()
                .filter(Objects::nonNull)
                .map(r -> r.toUpperCase().replace("ROLE_", "").trim())
                .anyMatch(PARENT_AUTHORITY_ROLES::contains);
    }

    public static Optional<String> resolveParentAuthorityRole(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return Optional.empty();
        }
        List<String> priority = List.of("OWNER", "SUPER_ADMIN", "COMPANY_ADMIN", "ADMIN");
        Set<String> normalized = roles.stream()
                .filter(Objects::nonNull)
                .map(r -> r.toUpperCase().replace("ROLE_", "").trim())
                .collect(Collectors.toSet());
        return priority.stream().filter(normalized::contains).findFirst();
    }

    public static Optional<String> resolveActingAuthorityRole(Collection<String> roles) {
        Optional<String> parent = resolveParentAuthorityRole(roles);
        if (parent.isPresent()) {
            return parent;
        }
        if (roles == null || roles.isEmpty()) {
            return Optional.empty();
        }
        return roles.stream()
                .filter(Objects::nonNull)
                .map(r -> r.toUpperCase().replace("ROLE_", "").trim())
                .filter(r -> !r.isBlank())
                .findFirst();
    }

    public static Set<String> getEffectiveSubordinateRoles(Collection<String> userRoles) {
        LinkedHashSet<String> effective = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();

        if (userRoles != null) {
            for (String r : userRoles) {
                if (r != null && !r.isBlank()) {
                    String clean = r.toUpperCase().replace("ROLE_", "").trim();
                    if (effective.add(clean)) {
                        queue.add(clean);
                    }
                }
            }
        }

        getAuthenticatedUser().ifPresent(auth -> {
            if (auth.getSubordinateRoles() != null) {
                for (String sub : auth.getSubordinateRoles()) {
                    if (sub != null && !sub.isBlank()) {
                        String clean = sub.toUpperCase().replace("ROLE_", "").trim();
                        if (effective.add(clean)) {
                            queue.add(clean);
                        }
                    }
                }
            }
        });

        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (String child : STANDARD_ROLE_CHILDREN.getOrDefault(current, Collections.emptyList())) {
                if (effective.add(child)) {
                    queue.add(child);
                }
            }
        }
        return effective;
    }

    public static boolean hasAuthorityForRole(Collection<String> userRoles, String targetRole) {
        if (isParentAuthorityRole(userRoles)) {
            return true;
        }
        if (targetRole == null || targetRole.isBlank() || userRoles == null || userRoles.isEmpty()) {
            return false;
        }
        String cleanTarget = targetRole.toUpperCase().replace("ROLE_", "").trim();
        Set<String> effectiveRoles = getEffectiveSubordinateRoles(userRoles);
        return effectiveRoles.contains(cleanTarget) || effectiveRoles.contains("SYSTEM_ADMIN");
    }
}

