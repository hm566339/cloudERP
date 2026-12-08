# Existing Database Analysis (Per Microservice)

All 7 persistent backend microservices run on **PostgreSQL 16** (one isolated logical database per service inside `erp-db`, initialized by `db/init.sql`).

---

## 1. `ERP_System` — Database: `sso` (`erp_auth` local)
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V2`–`V19`) + Hibernate `update` | **40 Entities**
- **Core Tables:**
  - `organization` (PK `id` UUID, `organization_code` UK, `legal_name`, `display_name`, `status`, `access_mode`, `timezone`, `currency`, `deleted_at`)
  - `company` (PK `id`, FK `organization_id -> organization`, `company_code` UK, `company_name`, `gstin`, `pan`, `base_currency`, `active`)
  - `"user"` (PK `id`, FK `company_id -> company`, UK `(company_id, username)`, UK `(company_id, email)`, `emp_id`, `username`, `email`, `password`, `full_name`, `account_status`, `email_status`, `failed_login_count`, `locked_until`)
  - `organization_member` (PK `id`, FKs `organization_id`, `user_id`, `default_company_id`, UK `(organization_id, user_id)`)
  - `member_company_access` (PK `id`, FKs `organization_member_id`, `organization_id`, `company_id`)
  - `session`, `refresh_token_record`, `authorization_code`, `user_token`
- **RBAC & Modules:**
  - `module`, `module_route` (FK `module_id`, `api_pattern`, `service_url`, `route_order`, `active`), `organization_module`, `company_module`, `user_portal_access`
  - `feature`, `feature_permission` (FK `feature_id`, `action`, `permission_code` UK)
  - `role` (FK `company_id`, `template_id`, `parent_role_id`), `user_role`, `role_permission`, `user_permission`, `user_feature`
  - `organization_role_template`, `organization_role_template_permission`, `system_role_template`, `system_role_template_permission`
- **Billing, Settings & Platform:**
  - `subscription_plan` (`feature_flags_json` TEXT), `subscription_plan_module`, `subscription`, `company_subscription`, `invoice`, `payment`, `payment_event`, `enterprise_inquiries`
  - `organization_appearance` (`custom_palette` TEXT), `organization_settings`, `localization_settings`, `organization_regional_settings`, `organization_security_settings`
  - `user_manual_folders`, `user_manual_files`
  - `platform_admin`, `platform_role`, `platform_permission`, `platform_audit_log`, `support_access_session`
- **Enums:** `AccessMode`, `AccountStatus`, `CompanySubscriptionStatus`, `MembershipStatus`, `MemberType`, `OrganizationStatus`, `PermissionAction`, `Status`, `SubscriptionStatus`, `TokenType`, `PlatformAdminStatus`, `SupportSessionStatus`.

---

## 2. `account-main` — Database: `account` (`accounting` local)
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V1_1`–`V1_50`, baseline `1.39`) + Hibernate `update`
- **Key Tables:**
  - **Master & Ledger:** `company`, `country`, `unit_master`, `fiscal_year`, `accounting_period`, `voucher_sequence`, `account_category`, `account_group`, `chart_of_account`, `gl_balance_snapshot`, `bank_account`, `bank_transaction`
  - **Journals & Dimensions:** `gl_journal_entry` (UKs `idx_company_voucher_no`, `uk_gl_manufacturing_source`, `uk_gl_manufacturing_idempotency`), `gl_journal_line` (FK `journal_entry_id`, `account_id`; dimension UUID columns `branch_id`, `cost_center_id`, `project_id`, `department_id` — **no `cost_center` or `department` master table exists**)
  - **Budgets:** `budget_header`, `budget_line` (has raw `department_id` UUID, no FK)
  - **Expenses & Reimbursements:** `expense_category` (FK `expense_account_id -> chart_of_account`), `expense_claim` (raw `employee_id` UUID), `expense_claim_item`, `expense_request` (raw `employee_id` UUID + `employee_name` string), `reimbursement` (raw `employee_id` UUID)
  - **AR / AP / GST / e-Invoice:** `customer`, `customer_address`, `vendor`, `vendor_address`, `quotation`, `proforma_invoice`, `sales_order`, `delivery_challan`, `sales_invoice`, `credit_note`, `receipt_voucher`, `purchase_requisition`, `rfq`, `supplier_quotation`, `purchase_order`, `goods_receipt`, `purchase_return`, `ap_invoice`, `debit_note`, `ap_payment`, `payment_voucher`, `gst_registration`, `gst_slab`, `hsn_sac_master`, `electronic_credit_ledger`, `gstr2b_reconciliation`, `company_einvoice_config`, `einvoice_job`, `einvoice_outbox`, `einvoice_audit_log`, `einvoice_request` (`jsonb` payloads)
  - **Audit:** `audit_log` (`jsonb` `old_value`, `new_value`, indexed by company, entity, user).
- **Note:** Legacy workflow tables created in `V1_46` were dropped in `V1_48`.

---

## 3. `sales-crm` — Database: `crm_db`
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V1`–`V10`) + Hibernate `update` | **48 Tables, 29 Enums**
- **Key Tables:**
  - **Leads & Accounts:** `crm_lead`, `crm_lead_assignment_history`, `crm_lead_merge_history`, `crm_lead_score_log`, `crm_lead_tag_mapping`, `crm_lead_product_interest`, `crm_lead_import_batch`, `crm_account` (external ref `account_main_customer_id`), `crm_contact`, `crm_address`, `crm_account_contact_relation`
  - **Pipeline & Quotations:** `crm_sales_pipeline`, `crm_pipeline_stage`, `crm_opportunity`, `crm_opportunity_item`, `crm_opportunity_competitor`, `crm_opportunity_stage_history`, `crm_quotation`, `crm_quotation_item`, `crm_quotation_revision`
  - **Activities, Comms & Attribution:** `crm_activity`, `crm_task`, `crm_attachment`, `crm_conversation`, `crm_message`, `crm_call_log`, `crm_consent_log`, `crm_campaign`, `crm_lead_attribution`
  - **Integrations & Automation:** `crm_integration_channel`, `crm_tenant_integration`, `crm_integration_webhook_log`, `integration_providers`, `tenant_integrations`, `crm_automation_rule`, `crm_automation_action`, `crm_automation_execution_log`, `crm_round_robin_pool`, `crm_round_robin_member` (uses `user_id` UUID from Auth), `crm_company_setting`, `system_crm_default_config`, `crm_lead_status`, `crm_lead_source`, `crm_lost_reason`, `crm_tag`, `crm_custom_field_definition`, `crm_custom_field_value`, `crm_outbox`.

---

## 4. `inventory` — Database: `inventory`
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V5`–`V12`) + `schema_updated.dbml` + Hibernate `update` | **23 Tables**
- **Key Tables:**
  - **Catalog:** `product`, `product_category`, `unit_of_measure`, `product_uom`, `product_price`
  - **Warehouses & Stock:** `warehouse`, `warehouse_location`, `inventory_stock`, `product_batch`, `product_serial`, `stock_reservation`
  - **Movements & Valuation:** `stock_movement`, `stock_movement_line`, `stock_transfer`, `stock_transfer_line`, `stock_adjustment`, `stock_adjustment_line`, `opening_stock`, `opening_stock_line`, `inventory_cost_layer`, `inventory_valuation`, `inventory_period`, `inventory_snapshot`.

---

## 5. `manufacturing` — Database: `manufacturing`
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V1_1`–`V1_2`) + `manufacturing.dbml` + Hibernate `update` | **20 Tables**
- **Key Tables:**
  - **BOM & Profiles:** `manufacturing_product_profile`, `bom`, `bom_revision`, `bom_item`, `bom_output`
  - **Production:** `production_order`, `production_order_material`, `production_order_output`, `production_order_bom_snapshot`, `production_order_material_snapshot`, `material_consumption`, `production_completion`, `production_completion_line`, `production_scrap`, `production_wip`, `production_genealogy`, `production_cost`
  - **Integration & Operations:** `manufacturing_outbox`, `manufacturing_accounting_event`, `manufacturing_operation_record`.
  - **Note:** No `work_center` or `job_card` tables exist in `manufacturing`.

---

## 6. `workflow-service` — Database: `workflow_db`
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V1`–`V14`) + `workflow_schema.dbml` + Hibernate `validate` | **36 Tables**
- **Key Tables:**
  - **Approval Engine:** `workflow_definition`, `workflow_stage`, `workflow_approver`, `workflow_transition`, `workflow_transaction` (UQ `(company_id, document_type, document_id)`), `workflow_task`, `workflow_action` (`jsonb`), `workflow_comment`, `workflow_attachment`, `workflow_sla`, `workflow_notification`, `workflow_callback_log` (`jsonb`), `document_flow_config`
  - **Templates:** `organization_workflow_template` (+ stages/approvers/transitions/slas/log), `platform_workflow_template` (+ stages/approvers/transitions/slas/log)
  - **Automation Studio:** `automation_workflow` (`jsonb`), `automation_workflow_version` (`jsonb`), `automation_execution` (`jsonb`), `automation_step_execution` (`jsonb`), `automation_branch_coordination` (`jsonb`), `automation_webhook_endpoint`, `automation_schedule`, `automation_audit_event` (`jsonb`), `automation_credential_ref`, `automation_folder`, `automation_template_folder`.

---

## 7. `communication-service` — Database: `communication_db`
- **Engine:** PostgreSQL 16 | **Schema Management:** Flyway (`V1`–`V5`) + Hibernate `validate` | **7 Tables**
- **Key Tables:** `notification_request` (UQ `(company_id, idempotency_key)`), `notification_delivery`, `chat_channel`, `chat_channel_member`, `chat_message`, `company_whatsapp_config`, `user_notification`.
- **Templates (`Thymeleaf`):** Includes `EMPLOYEE_PROVISIONING`, `USER_INVITATION`, `USER_VERIFICATION`, `PASSWORD_RESET`, `ORGANIZATION_CREATED`, `QUOTATION_EMAIL`, `RFQ_VENDOR_INVITATION`, `SALES_INVOICE`, `PURCHASE_INVOICE`, `CUSTOM`.

---

## 8. Duplicate / Missing Master Entities Identified Across Services
1. **Company Metadata:** `company` exists in `sso` (authoritative) AND is mirrored in `account-main` (`company` table).
2. **Customers & Vendors:** `customer` / `vendor` live in `account-main`, while `sales-crm` has `crm_account` / `crm_contact` referencing `account_main_customer_id`.
3. **Branches, Departments, Employees:** **NO authoritative HR/Employee/Branch/Department master database exists yet.**
   - `account-main` has raw UUID columns `employee_id` (`expense_claim`, `expense_request`, `reimbursement`), `department_id` (`gl_journal_line`, `budget_line`), `branch_id` (`gl_journal_line`), and `cost_center_id` (`gl_journal_line`, `purchase_requisition`).
   - `ERP_System` `"user"` has an `emp_id` string column for login accounts, but no employee lifecycle, org chart, attendance, or payroll data.
   - `sales-crm` assigns leads/tasks/round-robin pools using `auth_user_id` (`user_id` UUID).
