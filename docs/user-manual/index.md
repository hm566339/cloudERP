# Mark2 ERP & CRM — System Default User Manual

This manual documents the **System Default** configuration, day-to-day workflows, screens, permissions, and `workflow-service` automation templates across all **10 module folders** in Mark2 ERP & CRM.

---

## Global Architecture & "Sync to All Companies" Behavior

### How System Defaults Are Provisioned
- **SystemAdmin Global Templates (`workflow-service`):** Managed at `/super-admin/workflow-templates` (`PlatformWorkflowTemplatesPage`) under **Default Workflows** (`DefaultAutomationTemplatesPanel`). Built-in templates are seeded idempotently on startup by `SystemAdminAutomationTemplateServiceImpl.seedBuiltInTemplatesIfMissing()`.
- **New Company Provisioning:** When a new company is created, `provisionDefaultWorkflowsForCompany(companyId)` clones all `ACTIVE` system templates (`isSystemTemplate = true`) into the company's automation workspace with `updatedByUsername = "system-template-provisioner"`.
- **Sync to All Companies (`syncAllCompanies`):**
  - **Standard Sync (`overwriteExisting = false`):** Evaluates all `ACTIVE` system templates across all active companies. Skips company workflows that were customized by tenant admins, **upgrades unmodified clones** (`updatedByUsername == "system-template-provisioner"` when template `publishedVersion > clone.publishedVersion`), and aligns `folderName` if moved.
  - **Force Overwrite (`overwriteExisting = true`):** Replaces existing company clones with the latest system template graph and bumps their version.

---

## Module Index (Matching SystemAdmin Global Default Folders)

| # | Folder / Module | Default Seeded Workflows | Primary Service(s) | Manual File |
|---|---|---|---|---|
| 1 | **Sales** | 9 built-in templates | `account-main`, `workflow-service` | [01-sales.md](./01-sales.md) |
| 2 | **Purchase** | 7 built-in templates | `account-main`, `workflow-service` | [02-purchase.md](./02-purchase.md) |
| 3 | **Expenses** | 4 built-in templates | `account-main`, `workflow-service` | [03-expenses.md](./03-expenses.md) |
| 4 | **Account** | 4 built-in templates | `account-main`, `workflow-service` | [04-account.md](./04-account.md) |
| 5 | **Report** | 0 built-in templates *(1 statement digest in `Account`)* | `account-main`, `inventory` | [05-report.md](./05-report.md) |
| 6 | **GST** | 3 built-in templates | `account-main`, `workflow-service` | [06-gst.md](./06-gst.md) |
| 7 | **Inventory** | 5 built-in templates | `inventory`, `workflow-service` | [07-inventory.md](./07-inventory.md) |
| 8 | **CRM** | 11 built-in `workflow-service` templates + 3 `sales-crm` routing rules + 1 pool | `sales-crm`, `workflow-service` | [08-crm.md](./08-crm.md) |
| 9 | **General** | 0 built-in templates *(fallback folder for unassigned workflows)* | `ERP_System`, `workflow-service` | [09-general.md](./09-general.md) |
| 10 | **Manufacturing** | 5 built-in templates | `manufacturing`, `workflow-service` | [10-manufacturing.md](./10-manufacturing.md) |

---

## Audience Guide
- **SystemAdmin:** Use `/super-admin/workflow-templates` and `/super-admin/crm-defaults` to maintain global default templates, folder assignments, and run **Sync to All Companies**.
- **Company / Tenant Users (Owner, Admin, Accountant, Sales, Inventory, Production):** Operate day-to-day transactions under `/company/:companyId/...`, review pending approvals at `/company/:companyId/workflows/approvals`, and customize company-level automation clones at `/company/:companyId/automation`.
