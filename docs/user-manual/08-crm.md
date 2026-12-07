# 08. CRM Module — System Default User Manual

## 1. Module Overview
The **CRM** module (`sales-crm` microservice + `ERP/src/features/sales-crm`) manages **Leads**, **CRM Accounts & Contacts**, **Opportunities & Pipelines**, **CRM Quotations**, **Tasks & Activities**, **Customer Communications**, **Round-Robin & Lead Routing Automation**, **Marketplace & Webhook Integrations** (Facebook Lead Ads, Instagram, IndiaMART, TradeIndia, Custom Webhooks), and **CRM Settings & Master Taxonomy**.

---

## 2. System Default Behavior
- **Dual-Layer System Defaults:**
  1. **`sales-crm` Tenant Seeding (`CrmSettingServiceImpl` + `SystemCrmDefaultConfig`):**
     - **Default Round-Robin Pool:** Seeds `Default Inbound Sales Pool` (`active = true`, `isDefault = true`, `isSystemDefault = true`) per `companyId`, populated with active sales/admin members (falling back to tenant admin/owner if empty).
     - **3 Starter Lead-Routing Rules** (`isSystemDefault = true`, idempotent by `templateCode`):
       - `DEFAULT_INBOUND_LEAD_ROUND_ROBIN` (`LEAD_CREATED`): `source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null` → `AUTO_ASSIGN_ROUND_ROBIN` to `Default Inbound Sales Pool`.
       - `DEFAULT_MARKETPLACE_LEAD_ROUND_ROBIN` (`LEAD_CREATED`): `source == 'INDIAMART' || source == 'TRADEINDIA'` → `AUTO_ASSIGN_ROUND_ROBIN` to `Default Inbound Sales Pool`.
       - `DEFAULT_HOT_LEAD_AUTO_QUALIFY` (`LEAD_CREATED`): `score >= 70 && status == 'NEW'` → `UPDATE_FIELD` (`status = QUALIFIED`).
     - **Operational Defaults (`CrmCompanySetting`):** Quotation validity (`30` days), auto-convert approved quotation (`true`), currency (`INR`), tax display (`EXCLUSIVE`), max rep discount (`10.0%`), stale deal threshold (`7` days), require closed-lost reason (`true`), qualification/hot lead score thresholds, first-touch SLA, deduplication rules.
  2. **`workflow-service` Global Templates (`CRM` folder):** Provisions **11 active CRM workflow templates** handling follow-up tasks, timeline activities, hot-lead demos, account/contact creation, and sync-failure alerts.
- **Sync to All Companies:**
  - **Workflow Sync:** `/super-admin/workflow-templates` **Sync to All Companies** clones/updates the 11 CRM `workflow-service` templates.
  - **CRM Defaults Sync:** `/super-admin/crm-defaults` (`GlobalCrmDefaultsPage` / `AdminCrmDefaultsController`) syncs `SystemCrmDefaultConfig`, `Default Inbound Sales Pool`, and starter routing rules idempotently across companies.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| CRM Dashboard | `Sales & CRM → Dashboard` | `sales-crm/dashboard` | `CRM` (`DASHBOARD:READ`) |
| Leads | `Sales & CRM → Leads` | `sales-crm/leads` | `CRM_LEADS` (`LEADS:READ`) |
| Accounts & Contacts | `Sales & CRM → Accounts / Contacts` | `sales-crm/accounts`, `sales-crm/contacts` | `CRM_ACCOUNTS` (`CUSTOMERS:READ`) |
| Opportunities | `Sales & CRM → Opportunities` | `sales-crm/opportunities` | `CRM_OPPORTUNITIES` (`READ`) |
| Quotations | `Sales & CRM → Quotations` | `sales-crm/quotations` | `CRM_QUOTATIONS` (`READ`) |
| Tasks & Activities | `Sales & CRM → Tasks & Activities` | `sales-crm/tasks` | `CRM_ACTIVITIES` (`READ`) |
| Customer Communication | `Sales & CRM → Customer Communication` | `sales-crm/communications` | `CRM_COMMUNICATION` (`READ`) |
| Automation | `Sales & CRM → Automation` | `sales-crm/automation` | `CRM_AUTOMATION` (`READ`) |
| Integrations & Campaigns | `Sales & CRM → Integrations & Campaigns` | `sales-crm/integrations` | `CRM_INTEGRATIONS` (`READ`) |
| CRM Settings | `Sales & CRM → Settings` | `sales-crm/settings` | `CRM_SETTINGS` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Lead Capture, Auto-Routing & Qualification
1. Leads enter manually (`LeadsPage`), via Website Form, or via **Integrations & Campaigns** (`sales-crm/integrations` → `+ Connect Channel`).
2. `sales-crm` evaluates the 3 system default routing rules (round-robin assignment via `Default Inbound Sales Pool` + auto-qualify if `score >= 70`).
3. `workflow-service` fires `CRM_LEAD_CREATED` / `LEAD_CREATED` workflows to schedule instant first-touch call tasks and log source intake activities.
4. When qualified (`LEAD_QUALIFIED`) or converted (`CRM_LEAD_CONVERTED`), an Account, Contact, and Opportunity are created.

### 4.2 Opportunity Pipeline → Quotation → Win
1. Track deals across stages in `sales-crm/opportunities` (`OpportunitiesPage`). Stage changes (`CRM_OPPORTUNITY_STAGE_CHANGED` / `OPPORTUNITY_STAGE_CHANGED`) create stage-specific follow-up tasks.
2. Create a CRM Quotation in `sales-crm/quotations` (`QuotationsPage`).
3. Mark the deal Won (`OPPORTUNITY_WON`) to trigger win alerts and billing handoff.

### 4.3 Configuring CRM Defaults & Taxonomy
1. Open `sales-crm/settings` (`CrmSettingsPage`).
2. Use **Operational Defaults & SLAs** for quotation validity, discount caps, SLAs, and deduplication.
3. Use **Sources, Statuses & Tags** to manage Lead Sources, Lead Statuses, and Tags.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `CRM_LEAD_CREATED_ASSIGN_ALERT` | CRM Lead Created -> First-Touch SLA & Sales Manager Alert | `LEAD_CREATED` | Notifies Sales Manager and assigned rep for first-touch SLA follow-up. |
| `CRM_NEW_LEAD_INSTANT_FOLLOWUP` | New Lead Instant Follow-Up Task | `CRM_LEAD_CREATED` | Schedules an immediate first-call task on Lead creation. |
| `CRM_HOT_LEAD_PRIORITY_ALERT` | Hot Lead Priority Alert | `CRM_LEAD_CREATED` | When `score >= 70`, schedules a priority discovery demo task and logs a Hot Lead activity. |
| `CRM_INBOUND_CHANNEL_LEAD_INTAKE` | CRM Inbound Channel Lead Intake & Welcome | `CRM_LEAD_CREATED` | Logs an automated intake activity for Facebook, Instagram, IndiaMART, TradeIndia, or Webhook leads. |
| `CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT` | CRM Qualified Lead -> Auto-Create Account & Contact | `LEAD_QUALIFIED` | Auto-creates/links CRM Account and Contact (B2B vs Individual) and notifies rep. |
| `CRM_LEAD_CONVERTED_KICKOFF` | Lead Converted Kickoff Activity | `CRM_LEAD_CONVERTED` | Logs conversion kickoff note and creates a qualification call task. |
| `CRM_OPPORTUNITY_STAGE_FOLLOWUP` | CRM Opportunity Stage Follow-Up Automation | `OPPORTUNITY_CREATED,OPPORTUNITY_STAGE_CHANGED` | Creates stage-specific follow-up tasks as Opportunities move across stages. |
| `CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP` | Opportunity Proposal Follow-Up | `CRM_OPPORTUNITY_STAGE_CHANGED` | Creates a high-priority follow-up task when entering Proposal or Negotiation. |
| `CRM_OPPORTUNITY_WON_NOTIFY` | CRM Opportunity Won -> Deal Celebration & Billing Handoff | `OPPORTUNITY_WON` | Alerts Sales Manager & Accounts on high-value wins (`> 100000`), or sends standard win confirmation. |
| `CRM_TASK_FOLLOWUP_ALERT` | CRM Task Created -> Assignee Follow-Up Alert | `CRM_TASK_CREATED` | Notifies assignee and Sales team when a CRM Action Task is created. |
| `CRM_INTEGRATION_SYNC_FAILURE_ALERT` | CRM Integration Sync Failure Alert | `CRM_INTEGRATION_SYNC_FAILED` | Alerts Sales Manager and Admin via Email & Bell/Chat when a webhook/marketplace sync fails. |

---

## 6. Common Edge Cases / Troubleshooting
- **Lead not assigned via Round-Robin:** Verify `Default Inbound Sales Pool` in `sales-crm/automation` is `active = true` and has at least one active sales/admin member.
- **Duplicate tasks on Lead creation:** `sales-crm` intentionally avoids seeding `CREATE_TASK` / `LOG_ACTIVITY` rules so `workflow-service` remains the single source of follow-up tasks and timeline activities.
- **Webhook sync failing:** Check `sales-crm/integrations` sync health and verify the channel endpoint (`https://www.mark2.in/api/crm/integrations/...`) and verify token.
