package com.erp.account.modules.einvoice;

import com.erp.account.common.exception.UnauthorizedException;
import com.erp.account.modules.einvoice.config.IrisEInvoiceProperties;
import com.erp.account.modules.einvoice.controller.EInvoiceController;
import com.erp.account.modules.einvoice.entity.IrpGstinAuthorization;
import com.erp.account.modules.einvoice.entity.PlatformIrpProviderConfig;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import com.erp.account.modules.einvoice.repository.PlatformIrpProviderConfigRepository;
import com.erp.account.modules.einvoice.service.EInvoiceCryptoService;
import com.erp.account.modules.einvoice.service.EInvoiceService;
import com.erp.account.modules.einvoice.service.IrisReadinessService;
import com.erp.account.security.CurrentUserContext;
import org.hibernate.jpa.HibernatePersistenceProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IrisFoundationRuntimeValidationTest {

    @EnableConfigurationProperties(IrisEInvoiceProperties.class)
    static class IrisPropsTestConfig {
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
    }

    @Test
    @DisplayName("B. Spring Configuration: IrisEInvoiceProperties contains no YAML credentials and provides safe defaults")
    void testSpringPropertyBinding_NoYamlSecrets() {
        new ApplicationContextRunner()
                .withUserConfiguration(IrisPropsTestConfig.class)
                .run(ctx -> {
                    IrisEInvoiceProperties props = ctx.getBean(IrisEInvoiceProperties.class);
                    assertEquals("ERP_EINVOICE_SECURITY_MASTER_KEY", props.getSecurityMasterKeyReference());
                    assertEquals("https://api.sandbox.portal.irisirp.com", props.defaultPortalBaseUrl("SANDBOX"));
                    assertEquals("", props.defaultPortalBaseUrl("PRODUCTION"));
                });
    }

    @Test
    @DisplayName("C. Readiness Endpoint: MockMvc verifies unauthenticated block, DB-backed states, and zero secret leak")
    void testReadinessEndpoint_SecurityAndDbStates() throws Exception {
        EInvoiceService einvoiceService = Mockito.mock(EInvoiceService.class);
        PlatformIrpProviderConfigRepository repo = Mockito.mock(PlatformIrpProviderConfigRepository.class);
        IrisEInvoiceProperties props = new IrisEInvoiceProperties();
        EInvoiceCryptoService crypto = new EInvoiceCryptoService("01234567890123456789012345678901");
        IrisReadinessService readinessService = new IrisReadinessService(props, crypto, repo);

        EInvoiceController controller = new EInvoiceController(einvoiceService);
        ReflectionTestUtils.setField(controller, "irisReadinessService", readinessService);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        UUID companyId = UUID.randomUUID();

        // 1. Unauthenticated -> UnauthorizedException
        SecurityContextHolder.clearContext();
        CurrentUserContext.clearAll();
        Exception unauthEx = assertThrows(Exception.class, () ->
                mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness").param("environment", "SANDBOX")));
        assertTrue(unauthEx.getCause() instanceof UnauthorizedException || unauthEx instanceof UnauthorizedException);

        // 2. Authenticated SETTINGS user, DB empty -> IRIS_PLATFORM_NOT_CONFIGURED
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", "N/A",
                        List.of(new SimpleGrantedAuthority("SETTINGS:READ"))));
        CurrentUserContext.setUserId(UUID.randomUUID());
        CurrentUserContext.setCompanyId(companyId);
        when(repo.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness").param("environment", "SANDBOX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(false))
                .andExpect(jsonPath("$.data.readyForOnboarding").value(false))
                .andExpect(jsonPath("$.data.statusCode").value("IRIS_PLATFORM_NOT_CONFIGURED"));

        // 3. DB configured, PENDING_APPROVAL -> IRIS_PLATFORM_INTEGRATOR_PENDING_APPROVAL
        PlatformIrpProviderConfig cfg = PlatformIrpProviderConfig.builder()
                .provider(EInvoiceProviderType.IRIS_IRP)
                .environment("SANDBOX")
                .portalBaseUrl("https://api.sandbox.portal.irisirp.com")
                .coreBaseUrl("https://api.sandbox.core.irisirp.com")
                .encryptedPortalId(crypto.encrypt("sb-portal"))
                .encryptedPortalUsername(crypto.encrypt("sb-user"))
                .encryptedPortalPassword(crypto.encrypt("SUPER_SECRET_PORTAL_PW"))
                .encryptedCoreClientId(crypto.encrypt("sb-client"))
                .encryptedCoreClientSecret(crypto.encrypt("SUPER_SECRET_CLIENT_CS"))
                .approvalStatus(PlatformApprovalStatus.PENDING_APPROVAL)
                .isActive(true)
                .build();
        when(repo.findByProviderAndEnvironmentAndIsActiveTrue(EInvoiceProviderType.IRIS_IRP, "SANDBOX"))
                .thenReturn(Optional.of(cfg));

        String pendingJson = mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness").param("environment", "SANDBOX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(true))
                .andExpect(jsonPath("$.data.integratorApproved").value(false))
                .andExpect(jsonPath("$.data.readyForOnboarding").value(false))
                .andExpect(jsonPath("$.data.statusCode").value("IRIS_PLATFORM_INTEGRATOR_PENDING_APPROVAL"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(pendingJson.contains("SUPER_SECRET_PORTAL_PW"));
        assertFalse(pendingJson.contains("SUPER_SECRET_CLIENT_CS"));

        // 4. DB configured and VERIFIED_APPROVED -> IRIS_PLATFORM_READY
        cfg.setApprovalStatus(PlatformApprovalStatus.VERIFIED_APPROVED);
        String readyJson = mockMvc.perform(get("/api/account/v1/einvoice/iris/readiness").param("environment", "SANDBOX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(true))
                .andExpect(jsonPath("$.data.integratorApproved").value(true))
                .andExpect(jsonPath("$.data.readyForOnboarding").value(true))
                .andExpect(jsonPath("$.data.statusCode").value("IRIS_PLATFORM_READY"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(readyJson.contains("SUPER_SECRET_PORTAL_PW"));
        assertFalse(readyJson.contains("SUPER_SECRET_CLIENT_CS"));
    }

    @Test
    @DisplayName("A & D. V1_52, V1_53 and V1_54 Migration SQL execute cleanly in H2 PostgreSQL-mode, preserve data, and pass Hibernate ddl-auto=validate")
    void testV152ToV154MigrationSql_H2PostgresMode_AndHibernateValidate() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:iris_v154_validate;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        UUID companyId = UUID.randomUUID();
        UUID gstId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        jdbc.execute("CREATE TABLE IF NOT EXISTS company (id UUID PRIMARY KEY)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS gst_registration (id UUID PRIMARY KEY)");
        jdbc.update("INSERT INTO company (id) VALUES (?)", companyId);
        jdbc.update("INSERT INTO gst_registration (id) VALUES (?)", gstId);

        for (String path : List.of(
                "db/migration/V1_52__create_irp_gstin_authorization.sql",
                "db/migration/V1_53__create_platform_irp_provider_config.sql")) {
            String sql = new String(new ClassPathResource(path).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            for (String stmt : sql.split(";")) {
                String trimmed = stmt.trim();
                if (!trimmed.isEmpty()) {
                    jdbc.execute(trimmed);
                }
            }
        }

        // Insert existing rows BEFORE V1_54 to prove V1_54 preserves existing data
        UUID sbId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO platform_irp_provider_config (id, provider, environment, portal_base_url, core_base_url, encrypted_portal_id, approval_status) VALUES (?, 'IRIS_IRP', 'SANDBOX', 'https://api.sandbox.portal.irisirp.com', 'https://api.sandbox.core.irisirp.com', 'ENC:v1:abc', 'PENDING_APPROVAL')",
                sbId
        );
        UUID authId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO irp_gstin_authorization (id, organization_id, company_id, gst_registration_id, provider, environment, authorization_status, api_access_enabled) VALUES (?, ?, ?, ?, 'IRIS_IRP', 'SANDBOX', 'NOT_STARTED', FALSE)",
                authId, orgId, companyId, gstId
        );

        // Apply V1_54
        String v154Sql = new String(new ClassPathResource("db/migration/V1_54__add_base_entity_columns_to_irp_tables.sql").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        for (String stmt : v154Sql.split(";")) {
            String trimmed = stmt.trim();
            if (!trimmed.isEmpty()) {
                jdbc.execute(trimmed);
            }
        }

        // Existing rows preserved with is_deleted = FALSE
        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT is_deleted FROM platform_irp_provider_config WHERE id = ?", Boolean.class, sbId));
        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT is_deleted FROM irp_gstin_authorization WHERE id = ?", Boolean.class, authId));

        // Hibernate ddl-auto=validate against migrated schema
        LocalContainerEntityManagerFactoryBean emf = new LocalContainerEntityManagerFactoryBean();
        emf.setDataSource(ds);
        emf.setPersistenceProviderClass(HibernatePersistenceProvider.class);
        emf.setPackagesToScan();
        emf.setPersistenceUnitPostProcessors(pui -> {
            pui.addManagedClassName(PlatformIrpProviderConfig.class.getName());
            pui.addManagedClassName(IrpGstinAuthorization.class.getName());
        });
        emf.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        java.util.Properties jpaProps = new java.util.Properties();
        jpaProps.put("hibernate.hbm2ddl.auto", "validate");
        jpaProps.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        emf.setJpaProperties(jpaProps);
        emf.afterPropertiesSet();
        emf.getObject().close();
    }
}
