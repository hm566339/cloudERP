# 10. Manufacturing Module — System Default User Manual

## 1. Module Overview
The **Manufacturing** module (`manufacturing` microservice + `ERP/src/features/manufacturing`) manages discrete and batch production: **Bill of Materials (BOM)**, **Production Orders**, **Material Consumption (Raw Material Issue)**, **Work Centers & Job Cards**, **Work-in-Progress (WIP) Tracking**, **Production Completion & Finished Goods Output**, **Scrap Tracking**, and **Batches & Quality Control**.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **5 active Manufacturing automation templates** in the `Manufacturing` folder.
  - Cross-module integration:
    - **Inventory:** `ProductionStockOutIntegrationController` deducts raw materials on consumption; `ProductionStockInIntegrationController` receives finished goods on completion.
    - **Accounting:** `ManufacturingAccountingIntegrationController` / `ManufacturingAccountingEvent` posts WIP, material consumption, and finished goods valuation entries.
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing Manufacturing workflows to existing companies and upgrades unmodified clones.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Manufacturing Dashboard | `Manufacturing → Dashboard` | `manufacturing/dashboard` | `MANUFACTURING` (`DASHBOARD:READ`) |
| Bill of Materials (BOM) | `Manufacturing → Bill of Materials` | `manufacturing/boms` | `BILL_OF_MATERIALS` (`READ`) |
| Production Orders | `Manufacturing → Production Orders` | `manufacturing/production` | `PRODUCTION_ORDERS` (`READ`) |
| Material Consumption | `Manufacturing → Material Consumption` | `manufacturing/consumption` | `MATERIAL_CONSUMPTION` (`READ`) |
| Batches & Quality | `Manufacturing → Batches & Quality` | `manufacturing/batches` | `BATCHES` (`READ`) |
| Work Centers | `Manufacturing → Work Centers` | `manufacturing/work-centers` | `WORK_CENTERS` (`READ`) |
| Job Cards | `Manufacturing → Job Cards` | `manufacturing/job-cards` | `JOB_CARDS` (`READ`) |
| WIP Tracking | `Manufacturing → WIP Tracking` | `manufacturing/wip` | `WIP_TRACKING` (`READ`) |
| Manufacturing Audit | — | `manufacturing/audit` | `AUDIT_LOGS` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Create & Approve a Bill of Materials (BOM)
1. Navigate to `manufacturing/boms` (`BomPage`) and click **Create BOM** (`BomFormModal`).
2. Define the finished product, output quantity, and raw material components/quantities.
3. Approve the BOM (`BOM_APPROVED`), which notifies Production and Inventory Managers.

### 4.2 Production Order → Material Consumption → Completion & QC
1. Open `manufacturing/production` (`ProductionPage`) and create a **Production Order** (`ProductionOrderFormModal`) referencing an approved BOM.
   - High-value (`> 100000`) or high-quantity (`> 500`) orders route to Production Manager approval (`PRODUCTION_ORDER_CREATED`).
2. Issue raw materials via **Material Consumption** (`MaterialManagementModal`), posting `MATERIAL_CONSUMPTION_POSTED` to deduct Inventory and notify Accounts.
3. Track operations via **Work Centers**, **Job Cards**, and **WIP Tracking**.
4. Record finished goods output via **Production Completion** (`ProductionCompletionModal`), firing `WIP_COMPLETED` and stocking finished goods into Inventory.
5. Inspect output batches in `manufacturing/batches` (`BatchesPage`); failed QC triggers `BATCH_QUALITY_FAILED` escalation alerts.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `MFG_PRODUCTION_ORDER_APPROVAL_AND_NOTIFY` | Production Order Created -> Approval & Shop-Floor Notification | `PRODUCTION_ORDER_CREATED` | Routes high-value (`> 100000`) or high-quantity (`> 500`) orders to Production Manager approval; notifies Production & Inventory. |
| `MFG_BOM_APPROVED_NOTIFY` | Bill of Materials Approved -> Production & Inventory Notification | `BOM_APPROVED` | Notifies Production Manager and Inventory Manager when a BOM is approved. |
| `MFG_MATERIAL_CONSUMPTION_ALERT` | Material Consumption Posted -> Inventory & Accounts Alert | `MATERIAL_CONSUMPTION_POSTED` | Notifies Inventory Manager and Accounts & Billing when raw materials are consumed. |
| `MFG_BATCH_QUALITY_HOLD_ALERT` | Batch Quality Hold -> QC & Production Escalation Alert | `BATCH_QUALITY_FAILED` | Alerts Quality Manager and Production Manager when a batch fails quality inspection. |
| `MFG_JOB_CARD_AND_WIP_COMPLETION_NOTIFY` | WIP & Job Card Completed -> Finished Goods Ready Notification | `WIP_COMPLETED` | Notifies Production Manager and Inventory Manager when finished goods output is posted. |

---

## 6. Common Edge Cases / Troubleshooting
- **Cannot start Production Order:** Ensure the linked BOM is `APPROVED` (not `DRAFT`) and raw material stock is available in the source warehouse.
- **Material consumption fails on Inventory:** Check `inventory/stock` for component availability and ensure the Inventory period is open.
- **Batch placed on Quality Hold:** Review failed inspection details in `manufacturing/batches` before releasing finished goods for Sales Delivery Challans.
