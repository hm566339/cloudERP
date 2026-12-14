package com.mark2.hrms.config.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class AuthenticationFilter extends OncePerRequestFilter {

    private final SsoTokenVerifyClient ssoTokenVerifyClient;

    @Value("${sso.cookie-name:ACCESS_TOKEN}")
    private String cookieName;

    @Value("${app.service-auth.internal-token:${COMM_SERVICE_TOKEN:mark2-internal-comm-secret-token}}")
    private String internalServiceToken;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path != null && (path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/api-docs")
                || path.startsWith("/swagger-resources")
                || path.startsWith("/webjars")
                || path.equals("/swagger-ui.html"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            CurrentUserContext.clear();
            SecurityContextHolder.clearContext();

            String path = request.getRequestURI();
            String accessToken = extractAccessToken(request);

            if (hasText(accessToken)) {
                SsoTokenVerifyResponse verifyResponse = ssoTokenVerifyClient.verifyToken(accessToken);
                if (isVerificationResponseUsable(verifyResponse)) {
                    authenticateUser(verifyResponse, request);
                } else {
                    log.warn("SSO verification rejected for path [{}]", path);
                }
            } else if (isValidServiceToken(request)) {
                authenticateInternalService(request);
            }

            filterChain.doFilter(request, response);
        } finally {
            CurrentUserContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private boolean isVerificationResponseUsable(SsoTokenVerifyResponse verifyResponse) {
        if (verifyResponse == null || !verifyResponse.isValid()) {
            return false;
        }
        SsoTokenVerifyResponse.SsoUser user = verifyResponse.getUser();
        if (user == null || user.getId() == null || !hasText(user.getUsername())) {
            return false;
        }
        return "ACTIVE".equalsIgnoreCase(user.getAccountStatus());
    }

    private void authenticateUser(SsoTokenVerifyResponse verifyResponse, HttpServletRequest request) {
        SsoTokenVerifyResponse.SsoUser user = verifyResponse.getUser();
        CurrentUserContext.setUserId(user.getId());
        CurrentUserContext.setUsername(user.getUsername());
        if (hasText(user.getFullName())) {
            CurrentUserContext.setUserFullName(user.getFullName());
        }
        AuthenticatedUser authenticatedUser = AuthenticatedUser.from(verifyResponse);
        if (user.getOrganizationId() != null) {
            CurrentUserContext.setOrganizationId(user.getOrganizationId());
            CurrentUserContext.setOrganizationCode(user.getOrganizationCode());
            CurrentUserContext.setAccessMode(user.getAccessMode());
        } else if (authenticatedUser != null && authenticatedUser.getOrganizationId() != null) {
            CurrentUserContext.setOrganizationId(authenticatedUser.getOrganizationId());
            CurrentUserContext.setOrganizationCode(authenticatedUser.getOrganizationCode());
            CurrentUserContext.setAccessMode(authenticatedUser.getAccessMode());
        }

        List<GrantedAuthority> authorities = SsoAuthorities.from(verifyResponse);

        UUID requestCompanyId = extractCompanyIdFromRequest(request);
        UUID verifiedCompanyId = authenticatedUser != null ? authenticatedUser.getCompanyId() : user.getCompanyId();
        boolean isSystemAdmin = SsoAuthorities.isSystemAdmin(authorities);
        boolean isOwner = authenticatedUser != null && authenticatedUser.hasActiveRole("OWNER");

        if (isSystemAdmin || isOwner) {
            UUID resolved = requestCompanyId != null ? requestCompanyId : verifiedCompanyId;
            if (resolved != null) {
                CurrentUserContext.setCompanyId(resolved);
            }
        } else {
            UUID resolved = verifiedCompanyId != null ? verifiedCompanyId : requestCompanyId;
            if (resolved != null) {
                CurrentUserContext.setCompanyId(resolved);
            }
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        MDC.put("userId", user.getId().toString());
        if (CurrentUserContext.getCompanyId() != null) {
            MDC.put("companyId", CurrentUserContext.getCompanyId().toString());
        }
    }

    private void authenticateInternalService(HttpServletRequest request) {
        UUID companyId = extractCompanyIdFromRequest(request);
        if (companyId == null) {
            log.warn("Missing X-Company-Id for internal service request [{}] {}",
                    request.getMethod(), request.getRequestURI());
            return;
        }
        UUID userId = UUID.fromString("00000000-0000-0000-0000-000000000000");
        String headerUserId = request.getHeader("X-User-Id");
        if (hasText(headerUserId)) {
            try {
                userId = UUID.fromString(headerUserId.trim());
            } catch (IllegalArgumentException ignored) {}
        }
        String username = hasText(request.getHeader("X-Username"))
                ? request.getHeader("X-Username").trim()
                : "internal-service";

        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setUsername(username);
        CurrentUserContext.setCompanyId(companyId);
        CurrentUserContext.setUserRole("SYSTEM_SERVICE");

        SsoTokenVerifyResponse synthetic = SsoTokenVerifyResponse.builder()
                .valid(true)
                .user(SsoTokenVerifyResponse.SsoUser.builder()
                        .id(userId)
                        .username(username)
                        .companyId(companyId)
                        .organizationId(companyId)
                        .accessMode("FULL")
                        .accountStatus("ACTIVE")
                        .role(List.of(SsoTokenVerifyResponse.SsoRole.builder().name("SYSTEM_SERVICE").status(true).build()))
                        .build())
                .build();

        AuthenticatedUser authenticatedUser = AuthenticatedUser.from(synthetic);
        List<GrantedAuthority> authorities = SsoAuthorities.from(synthetic);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUser, null, authorities));
    }

    private UUID extractCompanyIdFromRequest(HttpServletRequest request) {
        String header = request.getHeader("X-Company-Id");
        if (!hasText(header)) header = request.getHeader("X-COMPANY-ID");
        if (!hasText(header)) header = request.getHeader("x-company-id");
        if (hasText(header)) {
            try {
                return UUID.fromString(header.trim());
            } catch (IllegalArgumentException ex) {
                log.warn("Invalid UUID in X-Company-Id header: {}", header);
            }
        }
        String param = request.getParameter("companyId");
        if (hasText(param)) {
            try {
                return UUID.fromString(param.trim());
            } catch (IllegalArgumentException ex) {
                log.warn("Invalid UUID in companyId query param: {}", param);
            }
        }
        return null;
    }

    private String extractAccessToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    private boolean isValidServiceToken(HttpServletRequest request) {
        if (!hasText(internalServiceToken)) return false;
        String provided = request.getHeader("X-Service-Token");
        if (!hasText(provided)) return false;
        return MessageDigest.isEqual(
                provided.trim().getBytes(StandardCharsets.UTF_8),
                internalServiceToken.trim().getBytes(StandardCharsets.UTF_8));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
