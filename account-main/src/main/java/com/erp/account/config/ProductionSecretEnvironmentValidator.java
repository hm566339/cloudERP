package com.erp.account.config;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;
import org.springframework.util.StringUtils;

/**
 * Enforces fail-closed validation of mandatory production secrets before DataSource,
 * HikariCP, Flyway, or JPA initialization when the 'prod' profile is active.
 * Never logs or includes secret values in exception messages.
 */
public class ProductionSecretEnvironmentValidator implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private static final String INSECURE_DEV_DB_PASSWORD = "mohit";
    private static final String INSECURE_DEV_CALLBACK_SECRET = "erp-workflow-internal-callback-secret";

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        validate(event.getEnvironment());
    }

    public static void validate(ConfigurableEnvironment env) {
        if (env == null || !env.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }

        requireSecret(env, "DB_PASSWORD", "spring.datasource.password", INSECURE_DEV_DB_PASSWORD);
        requireSecret(env, "WORKFLOW_CALLBACK_SECRET", "workflow.callback.secret", INSECURE_DEV_CALLBACK_SECRET);
        requireSecret(env, "ERP_EINVOICE_SECURITY_MASTER_KEY", "erp.einvoice.security.master-key", null);
    }

    private static void requireSecret(
            ConfigurableEnvironment env,
            String envVarName,
            String propertyKey,
            String forbiddenDevDefault) {
        String rawProp = null;
        try {
            rawProp = env.getProperty(propertyKey);
        } catch (IllegalArgumentException unresolvedEx) {
            throw new IllegalStateException(
                    "Production startup blocked: mandatory secret '" + envVarName + "' (" + propertyKey + ") is not configured.");
        }

        String candidate = StringUtils.hasText(rawProp) ? rawProp : env.getProperty(envVarName);
        if (!StringUtils.hasText(candidate) || isUnresolvedPlaceholder(candidate)) {
            throw new IllegalStateException(
                    "Production startup blocked: mandatory secret '" + envVarName + "' (" + propertyKey + ") is missing or blank.");
        }
        if (forbiddenDevDefault != null && forbiddenDevDefault.equals(candidate.trim())) {
            throw new IllegalStateException(
                    "Production startup blocked: '" + envVarName + "' cannot use an insecure development default.");
        }
    }

    private static boolean isUnresolvedPlaceholder(String value) {
        String trimmed = value.trim();
        return trimmed.startsWith("${") && trimmed.endsWith("}");
    }
}
