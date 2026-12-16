package com.erp.gateway_service.config;

import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import java.lang.reflect.Field;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtAuthenticationFilterTest {

    @Test
    @DisplayName("The same valid token is validated and forwarded unchanged for SSO auth and organization APIs")
    void testSameValidTokenIsForwardedForProtectedSsoEndpoints() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
        keyPairGenerator.initialize(2048);
        KeyPair keyPair = keyPairGenerator.generateKeyPair();
        Field publicKeyField = JwtAuthenticationFilter.class.getDeclaredField("publicKey");
        publicKeyField.setAccessible(true);

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        publicKeyField.set(filter, keyPair.getPublic());

        String organizationId = "f997d7d6-366b-4af7-a9f6-93e699a3f87c";
        String token = Jwts.builder()
                .subject("owner@example.test")
                .claim("userId", "6e52b6cc-5d49-43b6-9aa4-9136242c8a9b")
                .claim("organizationId", organizationId)
                .claim("roles", List.of("OWNER"))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        String authorization = "Bearer " + token;

        for (String path : List.of(
                "/api/sso/me",
                "/api/sso/organization/appearance?organizationId=" + organizationId,
                "/api/sso/companies?organizationId=" + organizationId,
                "/api/sso/subscription?organizationId=" + organizationId)) {
            AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get(path)
                            .header(HttpHeaders.AUTHORIZATION, authorization)
                            .build());

            filter.filter(exchange, downstream -> {
                forwarded.set(downstream);
                return reactor.core.publisher.Mono.empty();
            }).block(Duration.ofSeconds(3));

            assertNotNull(forwarded.get(), path + " must reach the downstream service");
            assertEquals(authorization,
                    forwarded.get().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            assertEquals(List.of(organizationId),
                    forwarded.get().getRequest().getHeaders().get("X-Organization-Id"));
        }
    }

    @Test
    @DisplayName("A valid refresh token is rejected when presented to a protected endpoint")
    void testRefreshTokenIsRejectedAsAccessToken() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
        keyPairGenerator.initialize(2048);
        KeyPair keyPair = keyPairGenerator.generateKeyPair();
        Field publicKeyField = JwtAuthenticationFilter.class.getDeclaredField("publicKey");
        publicKeyField.setAccessible(true);

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        publicKeyField.set(filter, keyPair.getPublic());

        String refreshToken = Jwts.builder()
                .subject("user@example.test")
                .claim("token_type", "refresh")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/sso/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken)
                        .build());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> filter.filter(exchange, downstream -> reactor.core.publisher.Mono.empty())
                        .block(Duration.ofSeconds(3)));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    @DisplayName("Malformed, expired, wrong-signature, and missing tokens are rejected")
    void testInvalidAndMissingTokensAreRejected() throws Exception {
        KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
        keyPairGenerator.initialize(2048);
        KeyPair trustedKeyPair = keyPairGenerator.generateKeyPair();
        KeyPair untrustedKeyPair = keyPairGenerator.generateKeyPair();
        Field publicKeyField = JwtAuthenticationFilter.class.getDeclaredField("publicKey");
        publicKeyField.setAccessible(true);

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        publicKeyField.set(filter, trustedKeyPair.getPublic());

        String expiredToken = Jwts.builder()
                .subject("user@example.test")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(trustedKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        String wrongSignatureToken = Jwts.builder()
                .subject("user@example.test")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(untrustedKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();

        for (String token : List.of("not-a-jwt", expiredToken, wrongSignatureToken)) {
            assertUnauthorized(filter, token);
        }
        assertUnauthorized(filter, null);
    }

    private void assertUnauthorized(JwtAuthenticationFilter filter, String token) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/sso/me");
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(request.build());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> filter.filter(exchange, downstream -> reactor.core.publisher.Mono.empty())
                        .block(Duration.ofSeconds(3)));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    @DisplayName("Organization lookup /api/sso/organization/{code} must be recognized as public")
    void testOrganizationLookupIsPublic() {
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/mohit"));
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/mohit/"));
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/acme-corp"));
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/my-org-123"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/sso/auth/login",
            "/api/sso/auth/admin-login",
            "/api/sso/auth/register",
            "/api/sso/auth/select-company",
            "/api/sso/signup",
            "/api/sso/authorize",
            "/api/sso/token/exchange",
            "/api/sso/token/refresh",
            "/api/sso/company/open",
            "/api/sso/token/verify",
            "/api/sso/auth/logout",
            "/api/sso/user/verify-email",
            "/api/sso/user/forgot-password",
            "/api/sso/user/reset-password",
            "/api/sso/session/sso/callback",
            "/api/sso/session/sso/refresh",
            "/api/sso/session/sso/logout",
            "/api/sso/module-routes/internal/routes",
            "/api/crm/integrations/oauth/FACEBOOK/callback",
            "/api/crm/integrations/oauth/FACEBOOK/callback/",
            "/api/crm/integrations/webhook/wh-12345",
            "/api/billing/v1/plans",
            "/api/sso/billing/v1/plans",
            "/api/billing/v1/trial/start",
            "/api/sso/billing/v1/trial/start",
            "/api/billing/webhook/razorpay",
            "/api/sso/billing/webhook/stripe",
            "/swagger-ui/index.html",
            "/api-docs",
            "/v3/api-docs/swagger-config",
            "/actuator/health"
    })
    @DisplayName("Standard public endpoints must bypass authentication")
    void testStandardPublicEndpoints(String path) {
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("GET", path));
    }

    @Test
    @DisplayName("Public user registration is public only for POST /api/sso/user")
    void testPublicUserRegistration() {
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("POST", "/api/sso/user"));
        assertTrue(JwtAuthenticationFilter.isPublicEndpoint("POST", "/api/sso/user/"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/user"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Organization admin endpoints — all require authentication
            "/api/sso/organization/appearance",
            "/api/sso/organization/appearance/",
            "/api/sso/organization/appearance/reset",
            "/api/sso/organization/companies",
            "/api/sso/organization/companies/",
            "/api/sso/organization/subscription",
            "/api/sso/organization/subscription/",
            "/api/sso/organization/profile",
            "/api/sso/organization/members",
            "/api/sso/organization/members/companies",
            "/api/sso/organization/members/123/companies",
            "/api/sso/organization/role-templates",
            "/api/sso/organization/permissions",
            "/api/sso/organization/login-portal",
            "/api/sso/organization/regional-settings",
            "/api/sso/organization/security",
            "/api/sso/organization/modules",
            "/api/sso/organization/settings",
            "/api/sso/organization/audit",
            // Other protected endpoints
            "/api/account/invoices",
            "/api/inventory/products",
            "/api/v1/workflow/definitions",
            "/api/v1/workflow/tasks/pending",
            "/api/sso/users",
            "/api/sso/companies"
    })
    @DisplayName("Protected and microservice endpoints must NOT be recognized as public")
    void testProtectedEndpointsRequireAuthentication(String path) {
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("GET", path));
    }

    @Test
    @DisplayName("Organization appearance PUT and POST must require authentication")
    void testOrganizationAppearanceMutationsRequireAuth() {
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("PUT", "/api/sso/organization/appearance"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("PUT", "/api/sso/organization/appearance/"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("POST", "/api/sso/organization/appearance/reset"));
    }

    @Test
    @DisplayName("Organization company and subscription mutations must require authentication")
    void testOrganizationCompanyAndSubscriptionMutationsRequireAuth() {
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("POST", "/api/sso/organization/companies"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("PUT", "/api/sso/organization/companies/some-id"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("DELETE", "/api/sso/organization/companies/some-id"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("POST", "/api/sso/organization/subscription"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("PUT", "/api/sso/organization/subscription"));
    }

    @Test
    @DisplayName("Public org lookup does not apply to paths with sub-segments beyond the org code")
    void testOrgLookupDoesNotMatchDeepPaths() {
        // /api/sso/organization/my-org/anything is NOT public even though my-org alone would be
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/my-org/companies"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/my-org/subscription"));
        assertFalse(JwtAuthenticationFilter.isPublicEndpoint("GET", "/api/sso/organization/my-org/members"));
    }
}
