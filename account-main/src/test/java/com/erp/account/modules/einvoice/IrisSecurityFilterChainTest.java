package com.erp.account.modules.einvoice;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.common.handler.GlobalExceptionHandler;
import com.erp.account.config.SecurityConfig;
import com.erp.account.modules.auth.dto.ssoresponse.AccountStatus;
import com.erp.account.modules.auth.dto.ssoresponse.PermissionResponse;
import com.erp.account.modules.auth.dto.ssoresponse.RoleResponse;
import com.erp.account.modules.auth.dto.ssoresponse.TokenVerifyResponse;
import com.erp.account.modules.auth.dto.ssoresponse.UserResponse;
import com.erp.account.modules.auth.service.SsoService;
import com.erp.account.modules.company.service.CompanyBootstrapService;
import com.erp.account.modules.einvoice.config.IrisEInvoiceProperties;
import com.erp.account.modules.einvoice.controller.EInvoiceController;
import com.erp.account.modules.einvoice.controller.PlatformIrpConfigController;
import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import com.erp.account.modules.einvoice.repository.PlatformIrpConfigAuditLogRepository;
import com.erp.account.modules.einvoice.repository.PlatformIrpProviderConfigRepository;
import com.erp.account.modules.einvoice.service.EInvoiceCryptoService;
import com.erp.account.modules.einvoice.service.EInvoiceService;
import com.erp.account.modules.einvoice.service.IrisReadinessService;
import com.erp.account.modules.einvoice.service.PlatformIrpConfigService;
import com.erp.account.modules.einvoice.service.impl.PlatformIrpConfigServiceImpl;
import com.erp.account.security.AuthenticationFilter;
import com.erp.account.security.CurrentUserContext;
import com.erp.account.security.CustomAccessDeniedHandler;
import com.erp.account.security.JwtAuthenticationEntryPoint;
import com.erp.account.security.authorization.FeatureGroupPermissionResolver;
import com.erp.account.security.authorization.SsoAuthorizationManager;
import com.erp.account.security.authorization.SsoAuthorizationProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(classes = IrisSecurityFilterChainTest.TestWebSecurityConfig.class)
class IrisSecurityFilterChainTest {

    @TestConfiguration
    @EnableWebMvc
    @EnableConfigurationProperties({SsoAuthorizationProperties.class, IrisEInvoiceProperties.class})
    @Import({
            SecurityConfig.class,
            AuthenticationFilter.class,
            FeatureGroupPermissionResolver.class,
            SsoAuthorizationManager.class,
            JwtAuthenticationEntryPoint.class,
            CustomAccessDeniedHandler.class,
            GlobalExceptionHandler.class
    })
    static class TestWebSecurityConfig {

        @Autowired
        void registerSsoYaml(ConfigurableEnvironment env) {
            YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
            yaml.setResources(new ClassPathResource("application-sso-auth.yml"));
            Properties props = yaml.getObject();
            if (props != null) {
                env.getPropertySources().addFirst(new PropertiesPropertySource("ssoAuthYaml", props));
            }
        }

        @Bean
        SsoService ssoService() {
            return Mockito.mock(SsoService.class);
        }

        @Bean
        CompanyBootstrapService companyBootstrapService() {
            return Mockito.mock(CompanyBootstrapService.class);
        }

        @Bean
        EInvoiceService einvoiceService() {
            return Mockito.mock(EInvoiceService.class);
        }

        @Bean
        EInvoiceCryptoService cryptoService() {
            return new EInvoiceCryptoService("01234567890123456789012345678901");
        }

        @Bean
        PlatformIrpProviderConfigRepository platformIrpProviderConfigRepository() {
            PlatformIrpProviderConfigRepository repo = Mockito.mock(PlatformIrpProviderConfigRepository.class);
            EInvoiceCryptoService crypto = cryptoService();
            PlatformIrpProviderConfig sb = PlatformIrpProviderConfig.builder()
                    .provider(EInvoiceProviderType.IRIS_IRP)
                    .environment("SANDBOX")
                    .portalBaseUrl("https://api.sandbox.portal.irisirp.com")
                    .coreBaseUrl("https://api.sandbox.core.irisirp.com")
                    .encryptedPortalId(crypto.encrypt("sb-portal"))
                    .encryptedPortalUsername(crypto.encrypt("sb-user"))
                    .encryptedPortalPassword(crypto.encrypt("SECRET_PORTAL_PW_SHOULD_NOT_LEAK"))
                    .encryptedCoreClientId(crypto.encrypt("sb-client"))
                    .encryptedCoreClientSecret(crypto.encrypt("SECRET_CORE_CS_SHOULD_NOT_LEAK"))
                    .approvalStatus(PlatformApprovalStatus.PENDING_APPROVAL)
                    .isActive(true)
                    .build();
            when(repo.findByProviderAndEnvironment(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                    .thenReturn(java.util.Optional.of(sb));
            when(repo.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                    .thenReturn(java.util.Optional.of(sb));
            when(repo.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "PRODUCTION"))
                    .thenReturn(java.util.Optional.empty());
            return repo;
        }

        @Bean
        PlatformIrpConfigAuditLogRepository platformIrpConfigAuditLogRepository() {
            return Mockito.mock(PlatformIrpConfigAuditLogRepository.class);
        }

        @Bean
        PlatformIrpConfigService platformIrpConfigService(
                PlatformIrpProviderConfigRepository repo,
                PlatformIrpConfigAuditLogRepository auditRepo,
                EInvoiceCryptoService crypto,
                IrisEInvoiceProperties props) {
            return new PlatformIrpConfigServiceImpl(repo, auditRepo, crypto, props);
        }

        @Bean
        PlatformIrpConfigController platformIrpConfigController(PlatformIrpConfigService service) {
            return new PlatformIrpConfigController(service);
        }

        @Bean
        IrisReadinessService irisReadinessService(
                IrisEInvoiceProperties props,
                EInvoiceCryptoService crypto,
                PlatformIrpProviderConfigRepository repo) {
            return new IrisReadinessService(props, crypto, repo);
        }

        @Bean
        EInvoiceController eInvoiceController(EInvoiceService einvoiceService, IrisReadinessService irisReadinessService) {
            EInvoiceController controller = new EInvoiceController(einvoiceService);
            ReflectionTestUtils.setField(controller, "irisReadinessService", irisReadinessService);
            return controller;
        }
    }

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @Autowired
    private SsoService ssoService;

    @Autowired
    private CompanyBootstrapService companyBootstrapService;

    @Autowired
    private EInvoiceService einvoiceService;

    private MockMvc mockMvc;

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID orgId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Mockito.reset(ssoService, companyBootstrapService, einvoiceService);
        when(companyBootstrapService.ensureCompanyByCode(eq("KASERA"), any())).thenReturn(companyId);
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
    }

    private TokenVerifyResponse buildSsoResponse(List<PermissionResponse> permissions) {
        UserResponse user = UserResponse.builder()
                .id(userId)
                .username("tester@mark2.in")
                .companyCode("KASERA")
                .fullName("Test User")
                .accountStatus(AccountStatus.ACTIVE)
                .role(List.of(RoleResponse.builder().name("Accountant").status(true).build()))
                .permissions(permissions)
                .build();

        return TokenVerifyResponse.builder()
                .valid(true)
                .user(user)
                .build();
    }

    private PermissionResponse permission(String module, String feature, String action) {
        return PermissionResponse.builder()
                .moduleName(module)
                .featureCode(feature)
                .permissionCode(feature + ":" + action)
                .action(action)
                .active(true)
                .allowed(true)
                .build();
    }

    @Test
    @DisplayName("1. Unauthenticated readiness request returns 401 on both URL mappings")
    void testUnauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/einvoice/iris/readiness"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("2. Authenticated user without SETTINGS permission returns 403 on both URL mappings")
    void testWithoutSettingsPermission_Returns403() throws Exception {
        when(ssoService.verifyToken("token-no-settings"))
                .thenReturn(buildSsoResponse(List.of(permission("ACCOUNT", "SALES_INVOICES", "READ"))));

        mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness")
                        .header("Authorization", "Bearer token-no-settings"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/einvoice/iris/readiness")
                        .header("Authorization", "Bearer token-no-settings"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("3. Authenticated SETTINGS user receives 200 readiness on both URL mappings with zero secrets leaked")
    void testWithSettingsPermission_Returns200AndNoSecrets() throws Exception {
        when(ssoService.verifyToken("token-settings"))
                .thenReturn(buildSsoResponse(List.of(permission("ACCOUNT", "SETTINGS", "READ"))));

        String body1 = mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness")
                        .param("environment", "SANDBOX")
                        .header("Authorization", "Bearer token-settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.environment").value("SANDBOX"))
                .andExpect(jsonPath("$.data.configured").value(true))
                .andExpect(jsonPath("$.data.integratorApproved").value(false))
                .andExpect(jsonPath("$.data.readyForOnboarding").value(false))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body1.contains("SECRET_PORTAL_PW_SHOULD_NOT_LEAK"));
        assertFalse(body1.contains("SECRET_CORE_CS_SHOULD_NOT_LEAK"));

        String body2 = mockMvc.perform(get("/api/v1/einvoice/iris/readiness")
                        .param("environment", "PRODUCTION")
                        .header("Authorization", "Bearer token-settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.environment").value("PRODUCTION"))
                .andExpect(jsonPath("$.data.configured").value(false))
                .andExpect(jsonPath("$.data.statusCode").value("IRIS_PLATFORM_NOT_CONFIGURED"))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body2.contains("SECRET_PORTAL_PW_SHOULD_NOT_LEAK"));
        assertFalse(body2.contains("SECRET_CORE_CS_SHOULD_NOT_LEAK"));
    }

    @Test
    @DisplayName("4. Cross-organization and cross-company GSTIN access rejected cleanly through filter chain")
    void testCrossOrgAndCrossCompanyRejected() throws Exception {
        UUID gstId = UUID.randomUUID();
        when(ssoService.verifyToken("token-settings"))
                .thenReturn(buildSsoResponse(List.of(permission("ACCOUNT", "SETTINGS", "READ"))));

        when(einvoiceService.getConfig(eq(companyId), eq(gstId), eq("SANDBOX")))
                .thenThrow(new ForbiddenException("Access denied: company does not belong to the active organization"));

        mockMvc.perform(get("/api/account/v1/einvoice/config")
                        .param("gstRegistrationId", gstId.toString())
                        .param("environment", "SANDBOX")
                        .header("Authorization", "Bearer token-settings"))
                .andExpect(status().isForbidden());

        UUID otherGstId = UUID.randomUUID();
        when(einvoiceService.getConfig(eq(companyId), eq(otherGstId), eq("SANDBOX")))
                .thenThrow(new BadRequestException("GST registration not found or does not belong to company", "INVALID_GST_REGISTRATION"));

        mockMvc.perform(get("/api/account/v1/einvoice/config")
                        .param("gstRegistrationId", otherGstId.toString())
                        .param("environment", "SANDBOX")
                        .header("Authorization", "Bearer token-settings"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("5. System Admin platform IRIS endpoints reject unauthenticated (401) and Org Admin (403), allow SYSTEM_ADMIN (200)")
    void testPlatformIrpAdminEndpoints_SystemAdminOnly() throws Exception {
        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/account/v1/admin/einvoice/iris/platform-config/SANDBOX"))
                .andExpect(status().isUnauthorized());

        // 2. Ordinary Organization Owner with SETTINGS permission -> 403
        UserResponse orgOwner = UserResponse.builder()
                .id(userId)
                .username("owner@mark2.in")
                .companyCode("KASERA")
                .fullName("Org Owner")
                .accountStatus(AccountStatus.ACTIVE)
                .role(List.of(RoleResponse.builder().name("ORGANIZATION_OWNER").status(true).build()))
                .permissions(List.of(permission("ACCOUNT", "SETTINGS", "READ")))
                .build();
        when(ssoService.verifyToken("token-org-owner"))
                .thenReturn(TokenVerifyResponse.builder().valid(true).user(orgOwner).build());

        mockMvc.perform(get("/api/account/v1/admin/einvoice/iris/platform-config/SANDBOX")
                        .header("Authorization", "Bearer token-org-owner"))
                .andExpect(status().isForbidden());

        // 3. System Admin -> 200 OK with masked values and zero secrets
        UserResponse sysAdmin = UserResponse.builder()
                .id(userId)
                .username("sysadmin@mark2.in")
                .companyCode("KASERA")
                .fullName("System Admin")
                .accountStatus(AccountStatus.ACTIVE)
                .role(List.of(RoleResponse.builder().name("SYSTEM_ADMIN").status(true).build()))
                .permissions(List.of())
                .build();
        when(ssoService.verifyToken("token-sys-admin"))
                .thenReturn(TokenVerifyResponse.builder().valid(true).user(sysAdmin).build());

        String body = mockMvc.perform(get("/api/account/v1/admin/einvoice/iris/platform-config/SANDBOX")
                        .header("Authorization", "Bearer token-sys-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(true))
                .andExpect(jsonPath("$.data.hasPortalPassword").value(true))
                .andExpect(jsonPath("$.data.hasCoreClientSecret").value(true))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.contains("SECRET_PORTAL_PW_SHOULD_NOT_LEAK"));
        assertFalse(body.contains("SECRET_CORE_CS_SHOULD_NOT_LEAK"));
    }
}
