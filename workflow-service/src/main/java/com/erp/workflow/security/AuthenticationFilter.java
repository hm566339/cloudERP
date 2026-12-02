package com.erp.workflow.security;

import com.erp.workflow.exception.UnauthorizedException;
import com.erp.workflow.security.authorization.AuthenticatedUser;
import com.erp.workflow.security.authorization.SsoAuthorities;
import com.erp.workflow.security.dto.sso.AccountStatus;
import com.erp.workflow.security.dto.sso.PermissionResponse;
import com.erp.workflow.security.dto.sso.RoleResponse;
import com.erp.workflow.security.dto.sso.TokenVerifyResponse;
import com.erp.workflow.security.dto.sso.UserResponse;
import com.erp.workflow.security.sso.SsoService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * SSO-based authentication filter for workflow-service with local JWT signature validation fallback.
 * <p>
 * Extracts access token from Authorization header or cookies and verifies it against the
 * central SSO service. If SSO verification is unreachable or returns invalid for trusted JWTs
 * (e.g., ADMIN_PANEL tokens), verifies JWT signature via public RSA key / HMAC secret.
 */
@Component
@Slf4j
public class AuthenticationFilter extends OncePerRequestFilter {

    private final SsoService ssoService;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${sso.cookie-name:access_token}")
    private String cookieName;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    @Autowired
    public AuthenticationFilter(SsoService ssoService, @Autowired(required = false) JwtTokenProvider jwtTokenProvider) {
        this.ssoService = ssoService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    public AuthenticationFilter(SsoService ssoService) {
        this(ssoService, null);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        return path != null && (path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/api-docs")
                || path.startsWith("/swagger-resources")
                || path.startsWith("/webjars")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/actuator"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        CurrentUserContext.clear();
        SecurityContextHolder.clearContext();

        String path = request.getRequestURI();
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase();
        String accessToken = extractAccessToken(request);

        log.info("AuthenticationFilter [INCOMING] -> [{}] {} from remote: {}, companyIdParam: {}, xCompanyIdHeader: {}",
                method, path, request.getRemoteAddr(), request.getParameter("companyId"), request.getHeader("X-Company-Id"));

        try {
            if (accessToken != null && !accessToken.isBlank()) {
                boolean authenticated = false;
                try {
                    log.debug("Verifying access token with SSO for [{}] {}", method, path);
                    TokenVerifyResponse verifyResponse = ssoService.verifyToken(accessToken);

                    if (isVerificationResponseUsable(verifyResponse)) {
                        authenticateUser(request, verifyResponse);
                        authenticated = true;
                    } else {
                        log.warn("AuthenticationFilter [REJECTED] -> SSO verification response rejected for [{}] {} (invalid/empty/inactive account).",
                                method, path);
                    }
                } catch (UnauthorizedException ex) {
                    log.warn("AuthenticationFilter [UNAUTHORIZED] -> SSO token verification failed for [{}] {}: {}",
                            method, path, ex.getMessage());
                } catch (Exception ex) {
                    log.warn("AuthenticationFilter [ERROR] -> SSO verification error for [{}] {}: {}",
                            method, path, ex.getMessage());
                }

                // Fallback to local JWT verification with public key or HMAC if SSO did not authenticate
                if (!authenticated && jwtTokenProvider != null && jwtTokenProvider.validateToken(accessToken)) {
                    log.info("AuthenticationFilter [FALLBACK] -> SSO unavailable/rejected; authenticating via verified JWT token for [{}] {}",
                            method, path);
                    authenticateUserFromJwt(request, accessToken);
                }
            } else if (isValidServiceToken(request)) {
                authenticateInternalService(request);
            } else {
                log.warn("AuthenticationFilter [NO_TOKEN] -> No access token provided for [{}] {}", method, path);
            }

            try {
                filterChain.doFilter(request, response);
            } finally {
                log.info("AuthenticationFilter [COMPLETED] -> [{}] {} responseStatus: {}",
                        method, path, response.getStatus());
            }
        } finally {
            CurrentUserContext.clear();
        }
    }

    private boolean isVerificationResponseUsable(TokenVerifyResponse verifyResponse) {
        if (verifyResponse == null || !verifyResponse.isValid()) {
            return false;
        }
        UserResponse user = verifyResponse.getUser();
        if (user == null || user.getId() == null || !hasText(user.getUsername())) {
            log.warn("SSO verification response missing valid user identity.");
            return false;
        }
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            log.warn("SSO verification rejected: account status is not ACTIVE (status={}) for user [{}].",
                    user.getAccountStatus(), user.getUsername());
            return false;
        }
        return true;
    }

    private void authenticateUser(HttpServletRequest request, TokenVerifyResponse verifyResponse) {
        UserResponse user = verifyResponse.getUser();
        String username = user.getUsername();
        UUID userId = user.getId();

        // Populate thread-local context
        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setUsername(username);
        if (user.getFullName() != null) {
            CurrentUserContext.setUserFullName(user.getFullName());
        }
        if (user.getOrganizationId() != null) {
            CurrentUserContext.setOrganizationId(user.getOrganizationId());
        }
        UUID resolvedCompanyId = user.getCompanyId();
        String headerCompanyId = request.getHeader("X-Company-Id");
        String paramCompanyId = request.getParameter("companyId");
        String candidateCompany = StringUtils.hasText(headerCompanyId) ? headerCompanyId : paramCompanyId;

        List<RoleResponse> allRoles = new ArrayList<>();
        if (user.getRole() != null) {
            allRoles.addAll(user.getRole());
        }
        if (verifyResponse.getRoles() != null) {
            allRoles.addAll(verifyResponse.getRoles());
        }

        boolean isPrivileged = allRoles.stream()
                .anyMatch(r -> r != null && ("SYSTEM_ADMIN".equalsIgnoreCase(r.getName()) || "OWNER".equalsIgnoreCase(r.getName())))
                || (verifyResponse.getMembership() != null && "OWNER".equalsIgnoreCase(verifyResponse.getMembership().getMemberType()));

        if (StringUtils.hasText(candidateCompany)) {
            try {
                UUID parsed = UUID.fromString(candidateCompany.trim());
                if (resolvedCompanyId == null || isPrivileged) {
                    resolvedCompanyId = parsed;
                }
            } catch (IllegalArgumentException ignored) {
                log.debug("Invalid UUID in company context: {}", candidateCompany);
            }
        }

        if (resolvedCompanyId != null) {
            CurrentUserContext.setCompanyId(resolvedCompanyId);
        }
        if (user.getOrganizationCode() != null) {
            CurrentUserContext.setOrganizationCode(user.getOrganizationCode());
        } else if (user.getCompanyCode() != null) {
            CurrentUserContext.setOrganizationCode(user.getCompanyCode());
        }
        if (user.getAccessMode() != null) {
            CurrentUserContext.setAccessMode(user.getAccessMode());
        }
        if (!allRoles.isEmpty() && allRoles.get(0) != null) {
            String firstRole = allRoles.get(0).getName();
            if (firstRole != null && !firstRole.isBlank()) {
                CurrentUserContext.setUserRole(firstRole);
            }
        } else if (verifyResponse.getMembership() != null && verifyResponse.getMembership().getMemberType() != null) {
            CurrentUserContext.setUserRole(verifyResponse.getMembership().getMemberType());
        }

        AuthenticatedUser authenticatedUser = AuthenticatedUser.from(verifyResponse);
        List<GrantedAuthority> authorities = SsoAuthorities.from(verifyResponse);

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        log.info("AuthenticationFilter [AUTHENTICATED] -> user: {}, userId: {}, role: {}, companyId: {}, orgId: {}, authoritiesCount: {} for [{}] {}",
                username, userId, CurrentUserContext.getUserRole() != null ? CurrentUserContext.getUserRole() : "NONE", CurrentUserContext.getCompanyId(), CurrentUserContext.getOrganizationId(), authorities.size(), request.getMethod(), request.getRequestURI());
    }

    private void authenticateUserFromJwt(HttpServletRequest request, String token) {
        UserPrincipal userPrincipal = jwtTokenProvider.parseUserFromToken(token);
        if (userPrincipal == null) {
            return;
        }

        UUID userId = userPrincipal.getUserId();
        String username = userPrincipal.getUsername();
        UUID companyId = userPrincipal.getCompanyId();
        String companyCode = userPrincipal.getCompanyCode();
        List<String> roles = userPrincipal.getRoles() != null ? userPrincipal.getRoles() : Collections.emptyList();

        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setUsername(username);
        if (companyId != null) {
            CurrentUserContext.setCompanyId(companyId);
            CurrentUserContext.setOrganizationId(companyId);
        }
        if (companyCode != null) {
            CurrentUserContext.setOrganizationCode(companyCode);
        }
        CurrentUserContext.setAccessMode(userPrincipal.getAccessMode() != null ? userPrincipal.getAccessMode() : "FULL");
        if (!roles.isEmpty()) {
            CurrentUserContext.setUserRole(roles.get(0));
        }

        List<RoleResponse> roleResponses = new ArrayList<>();
        for (String r : roles) {
            roleResponses.add(RoleResponse.builder().name(r).status(true).build());
        }

        UserResponse userResponse = UserResponse.builder()
                .id(userId)
                .username(username)
                .companyCode(companyCode)
                .organizationId(companyId)
                .organizationCode(companyCode)
                .accessMode(userPrincipal.getAccessMode() != null ? userPrincipal.getAccessMode() : "FULL")
                .accountStatus(AccountStatus.ACTIVE)
                .role(roleResponses)
                .features(Collections.emptyList())
                .permissions(Collections.emptyList())
                .build();

        TokenVerifyResponse syntheticVerifyResponse = TokenVerifyResponse.builder()
                .valid(true)
                .user(userResponse)
                .features(Collections.emptyList())
                .permissions(Collections.emptyList())
                .build();

        AuthenticatedUser authenticatedUser = AuthenticatedUser.from(syntheticVerifyResponse);
        List<GrantedAuthority> authorities = SsoAuthorities.from(syntheticVerifyResponse);

        Set<GrantedAuthority> allAuthorities = new LinkedHashSet<>(authorities);
        allAuthorities.addAll(userPrincipal.getAuthorities());

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, new ArrayList<>(allAuthorities));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        log.debug("Authenticated user [{}] from JWT with {} authorities", username, allAuthorities.size());
    }

    private String extractAccessToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        String token = extractCookieValue(request, cookieName);
        if (token != null && !token.isBlank()) {
            return token.trim();
        }
        token = extractCookieValue(request, "ACCESS_TOKEN");
        if (token != null && !token.isBlank()) {
            return token.trim();
        }
        token = extractCookieValue(request, "access_token");
        if (token != null && !token.isBlank()) {
            return token.trim();
        }
        token = extractCookieValue(request, "auth_token");
        if (token != null && !token.isBlank()) {
            return token.trim();
        }
        return null;
    }

    private String extractCookieValue(HttpServletRequest request, String name) {
        if (name == null) return null;
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equalsIgnoreCase(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private boolean isValidServiceToken(HttpServletRequest request) {
        if (!StringUtils.hasText(internalServiceToken)) {
            return false;
        }
        String provided = request.getHeader("X-Service-Token");
        if (!StringUtils.hasText(provided)) {
            return false;
        }
        return MessageDigest.isEqual(
                provided.trim().getBytes(StandardCharsets.UTF_8),
                internalServiceToken.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    private void authenticateInternalService(HttpServletRequest request) {
        String headerCompanyId = request.getHeader("X-Company-Id");
        String paramCompanyId = request.getParameter("companyId");
        String candidateCompany = StringUtils.hasText(headerCompanyId) ? headerCompanyId : paramCompanyId;

        UUID companyId = null;
        if (StringUtils.hasText(candidateCompany)) {
            try {
                companyId = UUID.fromString(candidateCompany.trim());
            } catch (IllegalArgumentException ignored) {
                log.warn("AuthenticationFilter [SERVICE_TOKEN] -> Invalid companyId UUID: {}", candidateCompany);
                return;
            }
        }
        if (companyId == null) {
            log.warn("AuthenticationFilter [SERVICE_TOKEN] -> Missing X-Company-Id / companyId for internal service request [{}] {}",
                    request.getMethod(), request.getRequestURI());
            return;
        }

        UUID userId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        String headerUserId = request.getHeader("X-User-Id");
        if (StringUtils.hasText(headerUserId)) {
            try {
                userId = UUID.fromString(headerUserId.trim());
            } catch (IllegalArgumentException ignored) {}
        }
        String username = StringUtils.hasText(request.getHeader("X-Username"))
                ? request.getHeader("X-Username").trim()
                : "internal-service";

        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setUsername(username);
        CurrentUserContext.setCompanyId(companyId);
        CurrentUserContext.setUserRole("SYSTEM_SERVICE");

        List<PermissionResponse> svcPerms = List.of(
                PermissionResponse.builder().featureCode("WORKFLOW_DEFINITIONS").action("READ").permissionCode("WORKFLOW_DEFINITIONS:READ").active(true).allowed(true).build(),
                PermissionResponse.builder().featureCode("WORKFLOW_DEFINITIONS").action("EXECUTE").permissionCode("WORKFLOW_DEFINITIONS:EXECUTE").active(true).allowed(true).build(),
                PermissionResponse.builder().featureCode("WORKFLOW_TASKS").action("WRITE").permissionCode("WORKFLOW_TASKS:WRITE").active(true).allowed(true).build()
        );
        List<RoleResponse> svcRoles = List.of(RoleResponse.builder().name("SYSTEM_SERVICE").build());

        UserResponse userResponse = UserResponse.builder()
                .id(userId)
                .username(username)
                .companyId(companyId)
                .organizationId(companyId)
                .accessMode("FULL")
                .accountStatus(AccountStatus.ACTIVE)
                .role(svcRoles)
                .permissions(svcPerms)
                .build();

        TokenVerifyResponse syntheticVerify = TokenVerifyResponse.builder()
                .valid(true)
                .user(userResponse)
                .roles(svcRoles)
                .permissions(svcPerms)
                .build();

        AuthenticatedUser authenticatedUser = AuthenticatedUser.from(syntheticVerify);
        List<GrantedAuthority> authorities = SsoAuthorities.from(syntheticVerify);

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        log.debug("Authenticated internal service call for companyId={} [{}] {}",
                companyId, request.getMethod(), request.getRequestURI());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
