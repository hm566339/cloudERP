package com.erp.account.modules.einvoice;

import com.erp.account.modules.einvoice.entity.*;
import com.erp.account.modules.einvoice.enums.EInvoiceProviderType;
import com.erp.account.modules.einvoice.enums.PlatformApprovalStatus;
import jakarta.persistence.*;
import org.flywaydb.core.Flyway;
import org.hibernate.jpa.HibernatePersistenceProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.util.StringUtils;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "real.pg.enabled", matches = "true")
class RealPostgresValidationTest {

    @Test
    @DisplayName("Real PostgreSQL: Flyway V1_50-V1_54, BaseEntity columns, constraints, ddl-auto=validate, pessimistic & optimistic locking")
    void testFullRealPostgresValidation() throws Exception {
        String url = firstNonBlank(System.getProperty("real.pg.url"), System.getenv("PG_TEST_URL"));
        if (!StringUtils.hasText(url)) {
            String host = firstNonBlank(System.getProperty("real.pg.host"), System.getenv("PG_TEST_HOST"), "127.0.0.1");
            String port = firstNonBlank(System.getProperty("real.pg.port"), System.getenv("PG_TEST_PORT"));
            String db = firstNonBlank(System.getProperty("real.pg.db"), System.getenv("PG_TEST_DB"));
            assertTrue(StringUtils.hasText(port) && StringUtils.hasText(db),
                    "Missing required PostgreSQL config: provide -Dreal.pg.url / PG_TEST_URL or (-Dreal.pg.port & -Dreal.pg.db)");
            url = "jdbc:postgresql://" + host + ":" + port + "/" + db;
        }
        String user = firstNonBlank(System.getProperty("real.pg.user"), System.getenv("PG_TEST_USER"));
        assertTrue(StringUtils.hasText(user), "Missing required PostgreSQL user: provide -Dreal.pg.user or PG_TEST_USER");
        String password = firstNonBlank(System.getProperty("real.pg.password"), System.getenv("PG_TEST_PASSWORD"), "");

        DriverManagerDataSource ds = new DriverManagerDataSource(url, user, password);
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        String pgVersion = jdbc.queryForObject("SELECT version()", String.class);
        System.out.println("REAL_PG_VERSION=" + pgVersion);
        assertNotNull(pgVersion);
        assertTrue(pgVersion.contains("PostgreSQL"));

        // Create minimal prerequisite tables (normally created prior to V1_50)
        jdbc.execute("CREATE TABLE IF NOT EXISTS organization (id UUID PRIMARY KEY, code VARCHAR(100), name VARCHAR(255), status VARCHAR(50))");
        jdbc.execute("CREATE TABLE IF NOT EXISTS company (id UUID PRIMARY KEY, organization_id UUID, code VARCHAR(100), name VARCHAR(255), legal_name VARCHAR(255), active BOOLEAN)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS gst_registration (id UUID PRIMARY KEY, company_id UUID, gstin VARCHAR(20), state_code VARCHAR(10), registration_type VARCHAR(50), is_active BOOLEAN)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS sales_invoice (id UUID PRIMARY KEY, company_id UUID, invoice_number VARCHAR(100))");

        // 1. Flyway baseline at 1_49 and migrate V1_50 through V1_53
        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .baselineVersion("1_49")
                .baselineOnMigrate(true)
                .target("1_53")
                .load()
                .migrate();

        UUID orgId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID gstId = UUID.randomUUID();
        jdbc.update("INSERT INTO organization (id, code, name, status) VALUES (?, 'PG_ORG', 'PG Org', 'ACTIVE') ON CONFLICT DO NOTHING", orgId);
        jdbc.update("INSERT INTO company (id, organization_id, code, name, legal_name, active) VALUES (?, ?, 'PG_COMP', 'PG Comp', 'PG Comp Pvt Ltd', true)",
                companyId, orgId);
        jdbc.update("INSERT INTO gst_registration (id, company_id, gstin, state_code, registration_type, is_active) VALUES (?, ?, '27AABCU9603R1ZM', '27', 'REGULAR', true)",
                gstId, companyId);

        // Insert pre-V1_54 records (both SANDBOX and PRODUCTION to verify env row isolation)
        UUID sbCfgId = UUID.randomUUID();
        UUID prodCfgId = UUID.randomUUID();
        jdbc.update("INSERT INTO platform_irp_provider_config (id, provider, environment, portal_base_url, core_base_url, encrypted_portal_id, approval_status) VALUES (?, 'IRIS_IRP', 'SANDBOX', 'https://api.sandbox.portal.irisirp.com', 'https://api.sandbox.core.irisirp.com', 'ENC:v1:sb', 'PENDING_APPROVAL')", sbCfgId);
        jdbc.update("INSERT INTO platform_irp_provider_config (id, provider, environment, portal_base_url, core_base_url, encrypted_portal_id, approval_status) VALUES (?, 'IRIS_IRP', 'PRODUCTION', 'https://prod.portal', 'https://prod.core', 'ENC:v1:prod', 'PENDING_APPROVAL')", prodCfgId);

        UUID authId = UUID.randomUUID();
        jdbc.update("INSERT INTO irp_gstin_authorization (id, organization_id, company_id, gst_registration_id, provider, environment, authorization_status, api_access_enabled) VALUES (?, ?, ?, ?, 'IRIS_IRP', 'SANDBOX', 'NOT_STARTED', false)",
                authId, orgId, companyId, gstId);

        // 2. Migrate V1_54
        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        // 3. Verify V1_50..V1_55 in flyway_schema_history
        Integer successCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version IN ('1.50','1.51','1.52','1.53','1.54','1.55') AND success = true",
                Integer.class);
        assertEquals(6, successCount, "All migrations V1_50 through V1_55 must succeed in flyway_schema_history");

        Integer outboxCols = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_name = 'einvoice_outbox' AND column_name IN ('correlation_id','lease_expires_at','version')",
                Integer.class);
        assertEquals(3, outboxCols, "V1_55 must add correlation_id, lease_expires_at, and version to einvoice_outbox");

        // 4. Verify all 6 BaseEntity columns on both IRP tables
        for (String table : List.of("irp_gstin_authorization", "platform_irp_provider_config")) {
            Integer colCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_name = ? AND column_name IN ('created_by_username','updated_by_username','is_deleted','deleted_by','deleted_by_username','deleted_at')",
                    Integer.class, table);
            assertEquals(6, colCount, "Missing BaseEntity columns on " + table);
        }

        // 5. Verify existing pre-V1_54 rows remain intact
        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT is_deleted FROM platform_irp_provider_config WHERE id = ?", Boolean.class, sbCfgId));
        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT is_deleted FROM platform_irp_provider_config WHERE id = ?", Boolean.class, prodCfgId));
        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT is_deleted FROM irp_gstin_authorization WHERE id = ?", Boolean.class, authId));

        // 6. Verify Unique Constraints (23505) & Foreign Keys (23503)
        assertSqlState(() -> jdbc.update(
                "INSERT INTO platform_irp_provider_config (id, provider, environment, portal_base_url, core_base_url, approval_status) VALUES (?, 'IRIS_IRP', 'SANDBOX', 'https://x', 'https://y', 'PENDING_APPROVAL')",
                UUID.randomUUID()), "23505");
        assertSqlState(() -> jdbc.update(
                "INSERT INTO irp_gstin_authorization (id, organization_id, company_id, gst_registration_id, provider, environment, authorization_status, api_access_enabled) VALUES (?, ?, ?, ?, 'IRIS_IRP', 'SANDBOX', 'NOT_STARTED', false)",
                UUID.randomUUID(), orgId, companyId, gstId), "23505");
        assertSqlState(() -> jdbc.update(
                "INSERT INTO irp_gstin_authorization (id, organization_id, company_id, gst_registration_id, provider, environment, authorization_status, api_access_enabled) VALUES (?, ?, ?, ?, 'IRIS_IRP', 'PRODUCTION', 'NOT_STARTED', false)",
                UUID.randomUUID(), orgId, UUID.randomUUID(), gstId), "23503");
        assertSqlState(() -> jdbc.update(
                "INSERT INTO irp_gstin_authorization (id, organization_id, company_id, gst_registration_id, provider, environment, authorization_status, api_access_enabled) VALUES (?, ?, ?, ?, 'IRIS_IRP', 'PRODUCTION', 'NOT_STARTED', false)",
                UUID.randomUUID(), orgId, companyId, UUID.randomUUID()), "23503");

        // 7. Hibernate ddl-auto=validate against real PostgreSQL
        LocalContainerEntityManagerFactoryBean emfBean = new LocalContainerEntityManagerFactoryBean();
        emfBean.setDataSource(ds);
        emfBean.setPersistenceProviderClass(HibernatePersistenceProvider.class);
        emfBean.setPackagesToScan();
        emfBean.setPersistenceUnitPostProcessors(pui -> {
            pui.addManagedClassName(PlatformIrpProviderConfig.class.getName());
            pui.addManagedClassName(PlatformIrpConfigAuditLog.class.getName());
            pui.addManagedClassName(IrpGstinAuthorization.class.getName());
            pui.addManagedClassName(IrpOnboardingAuditLog.class.getName());
            pui.addManagedClassName(OrganizationEInvoiceSetting.class.getName());
            pui.addManagedClassName(EInvoiceAuditLog.class.getName());
            pui.addManagedClassName(EInvoiceOutbox.class.getName());
        });
        emfBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties jpaProps = new Properties();
        jpaProps.put("hibernate.hbm2ddl.auto", "validate");
        jpaProps.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        emfBean.setJpaProperties(jpaProps);
        emfBean.afterPropertiesSet();
        EntityManagerFactory emf = emfBean.getObject();
        assertNotNull(emf);

        // 8. Pessimistic Locking (SELECT FOR UPDATE) on real PostgreSQL
        EntityManager em1 = emf.createEntityManager();
        em1.getTransaction().begin();
        PlatformIrpProviderConfig locked = em1.find(PlatformIrpProviderConfig.class, sbCfgId, LockModeType.PESSIMISTIC_WRITE);
        assertNotNull(locked);

        ExecutorService exec = Executors.newSingleThreadExecutor();
        Future<String> tx2Future = exec.submit(() -> {
            EntityManager em2 = emf.createEntityManager();
            try {
                em2.getTransaction().begin();
                em2.createNativeQuery("SET LOCAL lock_timeout = '300ms'").executeUpdate();
                em2.find(PlatformIrpProviderConfig.class, sbCfgId, LockModeType.PESSIMISTIC_WRITE);
                em2.getTransaction().commit();
                return "NO_CONTENTION";
            } catch (Exception ex) {
                if (em2.getTransaction().isActive()) em2.getTransaction().rollback();
                return "LOCK_CONTENTION";
            } finally {
                em2.close();
            }
        });
        assertEquals("LOCK_CONTENTION", tx2Future.get(5, TimeUnit.SECONDS));
        em1.getTransaction().commit();
        em1.close();
        exec.shutdown();

        // 9. Optimistic Locking (@Version) on real PostgreSQL
        EntityManager emA = emf.createEntityManager();
        EntityManager emB = emf.createEntityManager();
        PlatformIrpProviderConfig copyA = emA.find(PlatformIrpProviderConfig.class, sbCfgId);
        PlatformIrpProviderConfig copyB = emB.find(PlatformIrpProviderConfig.class, sbCfgId);
        emA.detach(copyA);
        emB.detach(copyB);

        emA.getTransaction().begin();
        copyA.setApprovalReference("REF-PG-1");
        emA.merge(copyA);
        emA.getTransaction().commit();
        emA.close();

        emB.getTransaction().begin();
        try {
            copyB.setApprovalReference("REF-PG-STALE");
            emB.merge(copyB);
            emB.getTransaction().commit();
            fail("Expected OptimisticLockException on stale merge");
        } catch (OptimisticLockException | RollbackException expected) {
            if (emB.getTransaction().isActive()) emB.getTransaction().rollback();
        } finally {
            emB.close();
        }

        emf.close();
        System.out.println("REAL_PG_VALIDATION_PASSED=true");
    }

    private static void assertSqlState(Runnable action, String expectedState) {
        try {
            action.run();
            fail("Expected SQLState " + expectedState);
        } catch (Exception ex) {
            Throwable t = ex;
            while (t != null) {
                if (t instanceof SQLException sqlEx && expectedState.equals(sqlEx.getSQLState())) {
                    return;
                }
                t = t.getCause();
            }
            fail("Expected SQLState " + expectedState + ", got: " + ex.getMessage());
        }
    }

    private static String firstNonBlank(String... values) {
        if (values == null) return "";
        for (String v : values) {
            if (StringUtils.hasText(v)) return v.trim();
        }
        return "";
    }
}
