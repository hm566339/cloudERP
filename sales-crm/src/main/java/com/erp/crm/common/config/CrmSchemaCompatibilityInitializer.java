package com.erp.crm.common.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Ensures additive CRM schema columns exist at startup even when Flyway or Hibernate ddl-auto is disabled.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
@Slf4j
public class CrmSchemaCompatibilityInitializer implements ApplicationRunner {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            if (product == null || !product.toLowerCase().contains("postgresql")) {
                return;
            }
        } catch (Exception e) {
            return;
        }

        String[] statements = new String[] {
                """
                ALTER TABLE crm_round_robin_pool
                    ADD COLUMN IF NOT EXISTS is_default BOOLEAN NOT NULL DEFAULT FALSE,
                    ADD COLUMN IF NOT EXISTS is_system_default BOOLEAN NOT NULL DEFAULT FALSE
                """,
                """
                ALTER TABLE crm_automation_rule
                    ADD COLUMN IF NOT EXISTS is_system_default BOOLEAN NOT NULL DEFAULT FALSE,
                    ADD COLUMN IF NOT EXISTS template_key VARCHAR(100)
                """,
                """
                CREATE UNIQUE INDEX IF NOT EXISTS uq_crm_auto_rule_company_template_key
                    ON crm_automation_rule (company_id, template_key)
                    WHERE template_key IS NOT NULL AND is_deleted = FALSE
                """,
                """
                ALTER TABLE crm_company_setting
                    ADD COLUMN IF NOT EXISTS tax_display_mode VARCHAR(20) NOT NULL DEFAULT 'EXCLUSIVE',
                    ADD COLUMN IF NOT EXISTS max_sales_rep_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 10.00,
                    ADD COLUMN IF NOT EXISTS stale_deal_threshold_days INT NOT NULL DEFAULT 7,
                    ADD COLUMN IF NOT EXISTS require_closed_lost_reason BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS hot_lead_score_threshold INT NOT NULL DEFAULT 75,
                    ADD COLUMN IF NOT EXISTS follow_up_cadence_days INT NOT NULL DEFAULT 3,
                    ADD COLUMN IF NOT EXISTS duplicate_lead_handling VARCHAR(30) NOT NULL DEFAULT 'MERGE_BY_CONTACT',
                    ADD COLUMN IF NOT EXISTS default_lead_assignment_mode VARCHAR(30) NOT NULL DEFAULT 'ROUND_ROBIN_POOL',
                    ADD COLUMN IF NOT EXISTS auto_create_opportunity_on_conversion BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS auto_schedule_stage_follow_up_tasks BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS working_timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
                    ADD COLUMN IF NOT EXISTS notify_assignee_on_lead_or_task BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS activity_reminder_minutes_before INT NOT NULL DEFAULT 30
                """,
                """
                ALTER TABLE system_crm_default_config
                    ADD COLUMN IF NOT EXISTS tax_display_mode VARCHAR(20) NOT NULL DEFAULT 'EXCLUSIVE',
                    ADD COLUMN IF NOT EXISTS max_sales_rep_discount_pct NUMERIC(5,2) NOT NULL DEFAULT 10.00,
                    ADD COLUMN IF NOT EXISTS stale_deal_threshold_days INT NOT NULL DEFAULT 7,
                    ADD COLUMN IF NOT EXISTS require_closed_lost_reason BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS hot_lead_score_threshold INT NOT NULL DEFAULT 75,
                    ADD COLUMN IF NOT EXISTS follow_up_cadence_days INT NOT NULL DEFAULT 3,
                    ADD COLUMN IF NOT EXISTS duplicate_lead_handling VARCHAR(30) NOT NULL DEFAULT 'MERGE_BY_CONTACT',
                    ADD COLUMN IF NOT EXISTS default_lead_assignment_mode VARCHAR(30) NOT NULL DEFAULT 'ROUND_ROBIN_POOL',
                    ADD COLUMN IF NOT EXISTS auto_create_opportunity_on_conversion BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS auto_schedule_stage_follow_up_tasks BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS working_timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
                    ADD COLUMN IF NOT EXISTS notify_assignee_on_lead_or_task BOOLEAN NOT NULL DEFAULT TRUE,
                    ADD COLUMN IF NOT EXISTS activity_reminder_minutes_before INT NOT NULL DEFAULT 30
                """,
                """
                ALTER TABLE crm_activity
                    ADD COLUMN IF NOT EXISTS duration_minutes INT,
                    ADD COLUMN IF NOT EXISTS duration_seconds INT,
                    ADD COLUMN IF NOT EXISTS call_outcome VARCHAR(50),
                    ADD COLUMN IF NOT EXISTS performed_by_name VARCHAR(150)
                """
        };

        for (String sql : statements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception e) {
                log.warn("Schema compatibility check skipped statement: {}", e.getMessage());
            }
        }
    }
}
