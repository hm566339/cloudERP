package com.mark2.hrms.config.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
@Slf4j
public class HrmsAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final SsoAuthorizationProperties properties;
    private final FeatureGroupPermissionResolver groupPermissionResolver;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public AuthorizationDecision authorize(Supplier<? extends Authentication> authenticationSupplier,
                                           RequestAuthorizationContext context) {
        HttpServletRequest request = context.getRequest();
        if (request.getDispatcherType() == DispatcherType.ASYNC || request.getDispatcherType() == DispatcherType.ERROR) {
            return new AuthorizationDecision(true);
        }

        Authentication authentication = authenticationSupplier.get();
        if (authentication == null || !authentication.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }

        String uri = normalizeUri(request);
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        if ("HEAD".equals(method)) method = "GET";
        if ("OPTIONS".equals(method)) return new AuthorizationDecision(true);

        String accessMode = CurrentUserContext.getAccessMode();
        if ("BLOCKED".equalsIgnoreCase(accessMode)) {
            log.warn("BLOCKED organization access denied for URI: {}", uri);
            return new AuthorizationDecision(false);
        }
        if ("READ_ONLY".equalsIgnoreCase(accessMode) && isBusinessMutation(method)) {
            log.warn("READ_ONLY organization mutation denied for URI: {}", uri);
            return new AuthorizationDecision(false);
        }

        Object principal = authentication.getPrincipal();
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();

        if ((principal instanceof AuthenticatedUser authUser && authUser.isSystemAdmin())
                || SsoAuthorities.isSystemAdmin(authorities)
                || SsoAuthorities.isSystemService(authorities)) {
            return new AuthorizationDecision(true);
        }

        String requestedModule = getRequestedModule(uri);
        if (requestedModule == null) {
            log.warn("No SSO authorization module mapped for URI: {}. Denying access (fail closed).", uri);
            return new AuthorizationDecision(false);
        }

        List<String> requiredActions = getRequiredActions(uri, method);
        if (requiredActions.isEmpty()) {
            log.warn("No authorization action derived for [{}] {} {}. Denying access.", method, uri, requestedModule);
            return new AuthorizationDecision(false);
        }

        AuthenticatedUser authenticatedUser = (principal instanceof AuthenticatedUser u) ? u : null;
        Set<FeatureGroupPermissionResolver.ModuleAction> effectivePermissions =
                groupPermissionResolver.effectivePermissions(authenticatedUser, authorities);

        for (String action : requiredActions) {
            boolean granted = false;
            if (authenticatedUser != null) {
                granted = authenticatedUser.hasPermission(requestedModule, action);
            }
            if (!granted) {
                granted = SsoAuthorities.hasModuleAction(authorities, requestedModule, action)
                        || SsoAuthorities.hasFeatureAction(authorities, requestedModule, action);
            }
            if (!granted) {
                granted = effectivePermissions.contains(new FeatureGroupPermissionResolver.ModuleAction(
                        SsoAuthorities.normalize(requestedModule), SsoAuthorities.normalize(action)));
            }
            if (!granted && "EXPORT".equalsIgnoreCase(action) && uri.contains("/reports/")) {
                granted = (authenticatedUser != null && authenticatedUser.hasPermission("HR_REPORTS", "EXPORT"))
                        || SsoAuthorities.hasModuleAction(authorities, "HR_REPORTS", "EXPORT")
                        || SsoAuthorities.hasFeatureAction(authorities, "HR_REPORTS", "EXPORT");
            }
            if (granted) {
                return new AuthorizationDecision(true);
            }
        }

        log.warn("AUTHORIZATION DENIED. URI: {} module: {} required actions: {}", uri, requestedModule, requiredActions);
        return new AuthorizationDecision(false);
    }

    private List<String> getRequiredActions(String uri, String method) {
        List<String> actions = new ArrayList<>();
        String suffixAction = properties.actionForSuffix(uri);
        if (suffixAction != null && !suffixAction.isBlank()) {
            String upper = suffixAction.toUpperCase(Locale.ROOT);
            actions.add(upper);
            if ("POST".equals(upper) || "REVERSE".equals(upper)) {
                actions.add("WRITE");
                actions.add("UPDATE");
            } else if ("CONFIRM".equals(upper)) {
                actions.add("WRITE");
                actions.add("UPDATE");
                actions.add("APPROVE");
            } else if ("CANCEL".equals(upper)) {
                actions.add("WRITE");
                actions.add("DELETE");
            }
        } else {
            actions.addAll(properties.actionsForMethod(method));
        }

        if (properties.isWriteImpliesCreateUpdate() && !actions.contains("WRITE")) {
            for (String action : actions) {
                if ("CREATE".equals(action) || "UPDATE".equals(action)) {
                    actions.add("WRITE");
                    break;
                }
            }
        }
        return actions.stream().distinct().toList();
    }

    private String getRequestedModule(String uri) {
        if (properties.getModules() == null) return null;
        Comparator<String> patternComparator = pathMatcher.getPatternComparator(uri);
        String bestPattern = null;
        String bestModule = null;

        for (Map.Entry<String, List<String>> entry : properties.getModules().entrySet()) {
            String moduleName = entry.getKey();
            if ("ALL_MODULES".equals(moduleName) || entry.getValue() == null) continue;
            for (String pattern : entry.getValue()) {
                if (pathMatcher.match(pattern, uri)) {
                    if (bestPattern == null || patternComparator.compare(pattern, bestPattern) < 0) {
                        bestPattern = pattern;
                        bestModule = moduleName;
                    }
                }
            }
        }
        return bestModule;
    }

    private String normalizeUri(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StringUtils.hasText(contextPath) && !"/".equals(contextPath) && uri != null && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        if (!StringUtils.hasText(uri)) return "/";
        int q = uri.indexOf('?');
        if (q >= 0) uri = uri.substring(0, q);
        int f = uri.indexOf('#');
        if (f >= 0) uri = uri.substring(0, f);
        while (uri.length() > 1 && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }
        return uri;
    }

    private boolean isBusinessMutation(String method) {
        return "POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method);
    }
}
