# Mark2 ERP — Purchase Requisitions Lifecycle & Automation Guide

This guide documents the **Purchase Requisitions (PR)** lifecycle in Mark2 ERP (`account-main`, `workflow-service`, and `ERP/src/features/purchase`), including exact creation inputs, line-item fields, `workflow-service` automations, approval rules, and downstream procurement handoffs.

---

## 1. Purchase Requisition End-to-End Flowchart

```mermaid
flowchart TD
    A["Create Purchase Requisition (PR)"] --> B["Save as DRAFT or Submit (SUBMITTED)"]
    B --> C{"Estimated Total > 50,000?"}
    C -- Yes --> D["Route to PURCHASE_MANAGER Approval"]
    C -- No --> E["Notify Requester: Ready for RFQ"]
    D -->|Approved| F["Status: APPROVED"]
    D -->|Returned| G["Reverted to DRAFT for Rework"]
    D -->|Rejected| H["Status: REJECTED (Reason Required)"]
    E --> F
    F --> I["Convert to RFQ / Purchase Order (PO)"]
```

### Plain-Language Reading Guide
1. **Create & Save/Submit:** A requester creates a PR with a **Required Date** and at least one **Line Item** (`PurchaseRequisitionForm`). It starts as `DRAFT` or is submitted directly (`SUBMITTED`).
2. **Value Threshold Check:** When `PURCHASE_REQUISITION_CREATED` is evaluated by `workflow-service`, requisitions with estimated total `> 50,000` route to **Purchase Manager** approval; requisitions `<= 50,000` send a "Ready for RFQ" email notification.
3. **Approval / Rework / Rejection:**
   - **Approved:** Moves to `APPROVED`, unlocking downstream RFQ and Purchase Order creation.
   - **Returned:** Workflow `onWorkflowReturned` reverts status back to `DRAFT` for edits.
   - **Rejected:** Moves to `REJECTED` (requires a rejection reason).
4. **Cancellation Rule:** A PR can be cancelled in `DRAFT` or `SUBMITTED`, but **cannot** be cancelled once `APPROVED` or already `CANCELLED`.

---

## 2. Creation Inputs (Form / API / DTO / Line-Item Fields)

**Frontend Routes:**
- List: `/company/:companyId/purchases/requisitions` (`PurchaseRequests.jsx`)
- Create / Edit: `/company/:companyId/purchases/purchase-requisitions/new` (`PurchaseRequisitionForm.jsx`)
- Detail: `/company/:companyId/purchases/purchase-requisitions/:id` (`PurchaseRequisitionDetail.jsx`)

**Backend DTOs:** `PurchaseRequisitionRequest`, `PurchaseRequisitionItemRequest`

### Header Fields (`PurchaseRequisitionRequest`)
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `requiredDate` | **Yes** | `@NotNull` — Frontend defaults to today's local date (`getTodayLocalDate()`) |
| `items` | **Yes** | `@NotEmpty`, `@Valid` — Minimum 1 `PurchaseRequisitionItemRequest` row |
| `requesterId` | Optional | UUID of the requesting user (falls back to authenticated user) |
| `requisitionName` | Optional | Descriptive title for the requisition |
| `departmentId` | Optional | Department UUID |
| `costCenterId` | Optional | Cost Center UUID |
| `priority` | Optional | Priority level (passed in workflow event metadata) |
| `purpose` | Optional | Business justification / purpose |
| `remarks` | Optional | General notes/remarks |

*(Note: `requisitionNumber` is auto-generated on the backend.)*

### Line-Item Fields (`PurchaseRequisitionItemRequest`)
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `itemName` | **Yes** | `@NotBlank` — Product or service name |
| `requestedQuantity` | **Yes** | `@NotNull`, `@DecimalMin("0.0001")` |
| `unit` | **Yes (UI)** | Required in `PurchaseRequisitionForm.jsx` validation |
| `requiredDate` | **Yes (UI)** | Defaults to header `requiredDate` in UI |
| `itemId` | Optional | Linked Inventory Product UUID |
| `description` | Optional | Item specification |
| `itemType` | Optional | `ItemType` enum |
| `estimatedUnitPrice` | Optional | `@DecimalMin("0.0")` — Used to compute `sum(requestedQuantity * estimatedUnitPrice)` for approval thresholds |
| `warehouseId` / `locationId` | Optional | Target Warehouse / Location UUID |
| `remarks` | Optional | Line-level notes |

### Carried Forward to Downstream RFQ / Purchase Order
When converting an `APPROVED` PR into an **RFQ** (`RFQs` / `RFQForm`) or **Purchase Order** (`PurchaseOrderCreate`), item references (`itemId`, `itemName`, `description`, `requestedQuantity`, `unit`, `estimatedUnitPrice`, `warehouseId`, `requiredDate`) carry forward into the downstream request.

---

## 3. Automations, Approvals & Triggers (`workflow-service` & `account-main`)

### System Default Workflow Template (`Purchase` Folder)
- **Template Key:** `PURCHASE_REQUISITION_APPROVAL` (`ERP Purchase Requisition -> Approval Flow`)
- **Trigger Event:** `PURCHASE_REQUISITION_CREATED`
- **Branch Condition:** `$trigger.amount > 50000`
  - **True (`> 50000`):** `erp:approval:submit` (`moduleName: PURCHASE`, `documentType: PURCHASE_REQUISITION`, `approverRole: PURCHASE_MANAGER`).
  - **False (`<= 50000`):** `connector:email` sends `"Purchase Requisition <number> Ready for RFQ"` to `createdByEmail`.

### Backend Domain Events (`PurchaseRequisitionServiceImpl`)
- `create()` publishes `purchase_requisition.created` with `amount = sum(requestedQuantity * estimatedUnitPrice)` and `currency = "INR"`.
- `submit()` (`DRAFT -> SUBMITTED`) publishes `purchase_requisition.submitted`.
- `approve()` (`SUBMITTED -> APPROVED`) publishes `purchase_requisition.approved`.
- `reject()` (`SUBMITTED -> REJECTED`) requires non-blank `reason` and publishes `purchase_requisition.rejected`.

### Workflow Adapter & Guards (`PurchaseRequisitionWorkflowAdapter` & Service Rules)
- **Self-Approval Guard:** `PurchaseRequisitionServiceImpl.approve()` blocks a requester from approving their own PR unless they hold `FINANCE_MANAGER`, `SYSTEM_ADMIN`, or `CFO`.
- **Lifecycle Statuses (`PurchaseRequisitionStatus`):** `DRAFT`, `SUBMITTED`, `APPROVED`, `REJECTED`, `CANCELLED`.
- **Adapter Callbacks (`PURCHASE_REQUISITION`):**
  - `onWorkflowSubmitted()` -> sets `SUBMITTED`.
  - `onWorkflowApproved()` -> calls `service.approve(...)`.
  - `onWorkflowRejected()` -> calls `service.reject(..., "Rejected via workflow")`.
  - `onWorkflowCancelled()` -> calls `service.cancel(...)`.
  - `onWorkflowReturned()` -> reverts status to `DRAFT`.
- **Implementation Notes / Configurable Items:**
  - `PurchaseRequisitionDocument.getAmount()` in `PurchaseRequisitionWorkflowAdapter` returns `BigDecimal.ZERO` when queried via the adapter directly, while `publishRequisitionEvent()` computes the real sum `sum(requestedQuantity * estimatedUnitPrice)`.
  - `departmentId` and `costCenterId` are stored on the PR header, and budget-limit checks are not hardcoded in `PURCHASE_REQUISITION_APPROVAL` (can be added as custom condition nodes in Automation Studio).
