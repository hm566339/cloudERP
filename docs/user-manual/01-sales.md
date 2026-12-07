# 01. Sales Module — System Default User Manual

## 1. Module Overview
The **Sales** module (`account-main` + `ERP/src/features/sales`) manages the end-to-end Quote-to-Cash lifecycle: **Quotations → Proforma Invoices (PI) → Sales Orders (SO) → Delivery Challans (DC) → Sales Invoices → Receipt Vouchers & Credit Notes**, alongside Customer masters and Sales Settings.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **9 active Sales automation templates** (seeded in the `Sales` folder via `SystemAdminAutomationTemplateServiceImpl.seedBuiltInTemplatesIfMissing()`).
  - Voucher numbering sequences are managed per company by `VoucherSequenceServiceImpl`.
  - Sales pipeline transitions are enforced by `SalesPipelineGuard` (backend) and `salesPipelineGuards.js` (frontend).
- **Sync to All Companies:**
  - Standard sync (`overwriteExisting = false`) provisions any missing Sales workflow templates to existing companies and upgrades unmodified clones (`updatedByUsername = "system-template-provisioner"`).
  - Tenant-edited Sales workflows are preserved unless SystemAdmin runs sync with `overwriteExisting = true`.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Customers | `Accounts → Masters → Customers` | `accounts/masters/customers` | `CUSTOMERS` (`READ`) |
| Quotations | `Accounts → Transactions → Sales` | `accounts/transactions/quotations` | `SALES_INVOICES` (`READ`) |
| Proforma Invoices | Sales Sub-Nav (`Proforma Invoices`) | `accounts/transactions/proforma-invoices` | `PROFORMA_INVOICES` |
| Sales Orders | Sales Sub-Nav (`Sales Orders`) | `accounts/transactions/sales-orders` | `SALES_ORDERS` |
| Delivery Challans | Sales Sub-Nav (`Delivery Challans`) | `accounts/transactions/delivery-challans` | `DELIVERY_CHALLANS` |
| Sales Invoices | Sales Sub-Nav (`Sales Invoices`) | `accounts/transactions/sales-invoices` | `SALES_INVOICES` |
| Receipt Vouchers | Sales Sub-Nav (`Receipt Vouchers`) | `accounts/transactions/receipt-vouchers` | `RECEIPT_VOUCHERS` |
| Credit Notes | `Accounts → Transactions → Credit Notes` | `accounts/transactions/credit-notes` | `CREDIT_NOTES` (`READ`) |
| Sales Settings | `Accounts → Settings → Sales Settings` | `accounts/settings/sales` | `SETTINGS` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Quotation → Proforma Invoice → Sales Order
1. Navigate to `accounts/transactions/quotations` and create a Quotation (`QuotationFormModal`) with customer, line items, HSN/SAC, and GST rates.
2. Submit/approve the Quotation. Once approved (`QUOTATION_APPROVED`), convert it to a **Proforma Invoice** (`PIConversionFormModal`) or send the public acceptance link (`QuotationAcceptancePage`).
3. From **Proforma Invoices** (`ProformaInvoicesPage`), review and approve the PI, then convert to a **Sales Order** (`SalesOrderFromPiModal`).

### 4.2 Sales Order → Delivery Challan → Sales Invoice → Receipt Voucher
1. Open the approved **Sales Order** (`SalesOrdersPage` / `SalesOrderDetails`).
2. Dispatch goods by creating a **Delivery Challan** (`DeliveryChallanFromSoModal`), selecting the warehouse (`DeliveryChallanWarehouseSelect`), and confirming dispatch (`DeliveryChallanConfirmModal`). Confirming triggers inventory stock deduction via `DeliveryChallanIntegrationController`.
3. Generate or post the **Sales Invoice** (`InvoiceFormModal` / `SalesInvoices`), or rely on the auto-draft invoice generated when `SALES_ORDER_APPROVED` fires.
4. Record customer payment via **Receipt Vouchers** (`ReceiptVouchers` / `PartialPaymentModal` / `AdvancePaymentModal`).

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `QUOTATION_APPROVAL_AND_PI_FLOW` | ERP Quotation Approval & PI Flow | `QUOTATION_CREATED` | Routes high-value or high-discount quotes to Sales Manager approval; sends Chat & Bell alerts. |
| `QUOTATION_APPROVED_AUTO_PI` | ERP Quotation Approved -> Auto Transfer to PI | `QUOTATION_APPROVED` | Notifies Sales & Accounts that the quote is unlocked for PI conversion. |
| `QUOTATION_REJECTED_REVISE_NOTIFY` | ERP Quotation Rejected -> Sales Rep Alert | `QUOTATION_REJECTED` | Alerts creator with rejection reason to revise the quotation. |
| `PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF` | ERP Proforma Invoice -> Finance Check & SO Handoff | `PROFORMA_INVOICE_CREATED` | Routes high-value PIs (`> 100000`) to Finance Manager approval; notifies Sales when ready for SO. |
| `SALES_ORDER_APPROVAL_AND_STOCK_CHECK` | ERP Sales Order -> Stock Check & Approval | `SALES_ORDER_CREATED` | Checks inventory availability; routes high-value SOs (`> 100000`) to Sales Manager approval. |
| `SALES_ORDER_APPROVED_AUTO_INVOICE` | ERP Sales Order Approved -> Auto Draft Invoice | `SALES_ORDER_APPROVED` | Auto-creates a draft Sales Invoice in `account-main` and notifies Accounts & Billing. |
| `DELIVERY_CHALLAN_DISPATCH_NOTIFY` | ERP Delivery Challan -> Dispatch & Billing Alert | `DELIVERY_CHALLAN_CONFIRMED` | Notifies customer and Accounts & Billing upon dispatch confirmation. |
| `SALES_INVOICE_POSTED_CUSTOMER_SEND` | ERP Sales Invoice Posted -> Customer & Ledger Alert | `SALES_INVOICE_POSTED` | Dispatches posted invoice notification to customer and Accounts & Billing. |
| `RECEIPT_VOUCHER_PAYMENT_ACK` | ERP Receipt Voucher -> Payment Receipt & Sales Close | `PAYMENT_RECEIVED` | Sends payment acknowledgment to customer and notifies Accounts & Billing. |

---

## 6. Common Edge Cases / Troubleshooting
- **Cannot convert Quotation to PI/SO:** `SalesPipelineGuard` blocks downstream conversion if the upstream Quotation/PI is still in `DRAFT` or `PENDING_APPROVAL`. Approve the pending request in `workflows/approvals` first.
- **Draft Invoice already exists after SO approval:** `SALES_ORDER_APPROVED_AUTO_INVOICE` creates a draft Sales Invoice automatically—open `SalesInvoices` to post it rather than creating a duplicate.
- **Insufficient stock on Delivery Challan:** Confirming a Delivery Challan requires available stock in the selected warehouse; check `inventory/stock` or `inventory/stock-reservations`.
