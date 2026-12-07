# 09. General Module — System Default User Manual

## 1. Module Overview
The **General** module (`ERP_System` SSO/Organization/RBAC/Appearance + `workflow-service` General folder) covers platform-wide administration and tenant settings: **General & Organization Settings**, **Users, Roles & Permissions**, **Security & Sessions**, **Notifications & Integrations**, **Audit Logs**, **Appearance & Themes (Theme Studio)**, **Subscription & Billing**, and **Workflow & Automation Studio**.

---

## 2. System Default Behavior
- **Workflow Folder Status (`General`):**
  - `SystemAdminAutomationTemplateServiceImpl` seeds **0 built-in templates** in the `General` folder.
  - `General` serves as the **default fallback folder** whenever a SystemAdmin creates a custom workflow template without specifying a `folderName`, or when a company creates a custom automation in Automation Studio without assigning a module folder.
- **New Organization / Company Defaults (`ERP_System`):**
  - `ModuleBootstrap` registers core platform modules (`INVENTORY`, `WORKFLOW`, `CRM`, `MANUFACTURING`, etc.) and gateway routes.
  - `OwnerRolePermissionBootstrap` seeds default Owner/Admin roles and permissions.
  - `OrganizationAppearanceServiceImpl` supports 6 enterprise Theme Studio palettes (`emerald`, `sage`, `ocean`, `lavender`, `terracotta`, `slate`) and 3 appearance modes (`light`, `dark`, `system`), defaulting to `emerald` (`#EEF4F2` / `#A7D7C5` / `#26996F`) on the frontend.
- **Sync to All Companies:**
  - Custom templates placed in `General` by SystemAdmin at `/super-admin/workflow-templates` and marked `ACTIVE` are cloned to all active companies on **Sync to All Companies**.

---

## 3. Key Screens & Navigation

| Screen | Sidebar / Settings Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Admin Dashboard | `SSO & Administration → Admin Dashboard` | `admin` | `SSO` (`DASHBOARD:READ`) |
| User Management | `SSO & Administration → User Management` | `users` | `USER_MANAGEMENT` (`USER:READ`) |
| Roles & Permissions | `Settings → Security → Roles` | `roles`, `security/roles` | `ROLE` (`READ`) |
| Session Management | `SSO & Administration → Session Management` | `sessions` | `SESSION_MANAGEMENT` (`SESSION:READ`) |
| General Settings | `Settings → General` | `settings/general` | Tenant Admin / Owner |
| Security Settings | `Settings → Security` | `settings/security` | Tenant Admin / Owner |
| Notifications | `Settings → Notifications` | `settings/notifications` | Tenant Admin / Owner |
| Appearance & Themes | `Settings → Appearance & Themes` | `settings/appearance` | Owner / Admin (`OrganizationAppearance`) |
| Subscription Plans | `Settings → Subscription Plans` | `settings/plans` / `subscription` | Owner / Admin |
| Audit & Logs | `Settings → Audit & Logs` | `settings/audit-logs` | `AUDIT_LOGS` (`READ`) |
| Automation Studio | `Workflow & Approvals → Automation Studio` | `automation` | `WORKFLOW_DEFINITIONS` (`READ`) |
| Approval Requests | `Workflow & Approvals → Approval Requests` | `workflows/approvals` | `WORKFLOW_TASKS` (`READ`) |
| SystemAdmin Global Templates | *(Super Admin)* `Platform → Workflow Templates` | `/super-admin/workflow-templates` | `SYSTEM_ADMIN` |

---

## 4. Step-by-Step User Workflows

### 4.1 Manage Users, Roles & Permissions
1. Navigate to `users` (`UserList`) to invite or manage company members.
2. Open `security/roles` (`RolePermissionsSettings`) to assign granular `READ`/`WRITE`/`APPROVE`/`EXPORT` permissions per module feature.

### 4.2 Customize Theme Studio & Branding
1. Navigate to `settings/appearance` (`AppearanceSettings`).
2. Select an **Appearance Mode** (`Light`, `Dark`, `System Default`) and one of the 6 **Theme Studio Palettes** (`Emerald Cloud`, `Sage Nature`, `Ocean Blue`, `Lavender`, `Terracotta`, `Slate Professional`).
3. Click **Save Changes** (`PUT /api/sso/organization/appearance`). Changes apply immediately across the sidebar, header, buttons, and surfaces, and persist across hard reloads (`F5`) via `localStorage` keyed by `organizationId`.

### 4.3 SystemAdmin Global Workflow Management
1. Log in as SystemAdmin and open `/super-admin/workflow-templates` (`PlatformWorkflowTemplatesPage`).
2. Browse the 10 module folders (`DefaultAutomationTemplatesPanel`), create or edit templates, and click **Sync to All Companies** to roll out active templates to tenants.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)
- **Active in `General` folder:** 0 built-in templates (fallback folder for custom cross-module or general-purpose templates).
- **Intended Default Flows / Placeholders:**
  - *New User Onboarding Welcome & Role Assignment Notification*
  - *Subscription Expiry / Quota Warning Alert*

---

## 6. Common Edge Cases / Troubleshooting
- **Theme resets or does not save for non-admin users:** Only `OWNER`, `ADMIN`, or `SYSTEM_ADMIN` can persist organization appearance (`OrganizationAppearanceServiceImpl.assertWritePermission`).
- **User cannot see a module in the sidebar:** Verify both the company's active subscription/modules (`CompanyModules`) and the user's assigned role permissions (`security/roles`).
