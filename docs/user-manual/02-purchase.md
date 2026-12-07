# 02. Purchase Module — System Default User Manual

## 1. Module Overview
The **Purchase** module (`account-main` + `ERP/src/features/purchase`) manages the Procure-to-Pay lifecycle: **Purchase Requisitions (PR) → Request for Quotation (RFQ) → Supplier Quotations & Comparison → Purchase Orders (PO) → Goods Receipts (GRN) → AP Invoices (Purchase Bills) → Payment Vouchers & Debit Notes**, along with Vendor masters and 3-way matching.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **7 active Purchase automation templates** in the `Purchase` folder.
  - Three-way matching validation (`ThreeWayMatchingService` + `PurchaseInvoiceValidationService`) compares PO, GRN, and AP Invoice quantities/amounts.
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing Purchase workflows to existing companies and updates unmodified clones without overwriting tenant-customized approval graphs.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Purchase Dashboard | `Purchase Management → Purchase Dashboard` | `purchases/dashboard` | `PURCHASES` (`DASHBOARD:READ`) |
| Vendors | `Accounts → Masters → Vendors` | `purchases/vendors` or `accounts/masters/vendors` | `VENDORS` (`READ`) |
| Purchase Requisitions | `Purchase Management → Purchase Requests` | `purchases/requisitions` / `accounts/transactions/purchase-requisitions` | `PURCHASE_REQUISITIONS` (`READ`) |
| RFQs | Purchase Sub-Nav (`RFQs`) | `purchases/rfqs` | `PURCHASE_ORDERS` (`READ`) |
| Supplier Quotations | `Purchase Management → Supplier Quotations` | `purchases/supplier-quotations` | `PURCHASE_ORDERS` (`READ`) |
| Quote Comparison | Compare from RFQ | `purchases/supplier-quotations/compare/:rfqId` | `PURCHASE_ORDERS` (`READ`) |
| Purchase Orders | `Purchase Management → Purchase Orders` | `purchases/purchase-orders` | `PURCHASE_ORDERS` (`READ`) |
| Goods Receipts (GRN) | `Purchase Management → Goods Receipts` | `purchases/goods-receipts` | `GOODS_RECEIPTS` (`READ`) |
| AP Invoices (Bills) | Purchase Sub-Nav (`AP Invoices`) | `purchases/invoices` | `PURCHASE_INVOICES` (`READ`) |
| Payment Vouchers | Purchase Sub-Nav (`Payments`) | `purchases/payments` | `PAYMENT_VOUCHERS` (`READ`) |
| Debit Notes | `Accounts → Transactions → Debit Notes` | `accounts/transactions/debit-notes` | `DEBIT_NOTES` (`READ`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Requisition → RFQ → Supplier Quote Comparison → PO
1. Create a **Purchase Requisition** (`PurchaseRequisitionForm`) with requested items and quantities. If above threshold (`> 50000`), approve it in `workflows/approvals`.
2. Create and send an **RFQ** (`RFQForm` / `CreateRfqModal`) to selected Vendors.
3. Record incoming **Supplier Quotations** (`SupplierQuotationForm` / `CreateSupplierQuotationModal`) and open **Quote Comparison** (`QuotationComparison`) to select the winning vendor.
4. Generate a **Purchase Order** (`PurchaseOrderCreate`) and submit for approval if `> 100000`.

### 4.2 Goods Receipt (GRN) → AP Invoice → Vendor Payment
1. When goods arrive, open `purchases/goods-receipts` and create a **GRN** (`CreateGrnModal`) against the approved PO, assigning warehouse and bin/location (`CustomWarehouseSelect`, `CustomLocationCellSelect`). Posting updates inventory via `PurchaseInvoiceIntegrationController`.
2. Create and post the **AP Invoice** (`APInvoiceFormModal`), which runs 3-way matching against the PO and GRN.
3. Record vendor settlement via **AP Payments / Payment Vouchers** (`PaymentVoucherFormModal` or `CreateAdvancePaymentModal`).

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `PURCHASE_REQUISITION_APPROVAL` | ERP Purchase Requisition -> Approval Flow | `PURCHASE_REQUISITION_CREATED` | Routes high-value PRs (`> 50000`) to Purchase Manager approval. |
| `RFQ_DISPATCH_AND_QUOTE_ALERT` | ERP RFQ Sent -> Procurement & Vendor Alert | `RFQ_SENT` | Notifies Purchase & Procurement team when an RFQ is dispatched. |
| `SUPPLIER_QUOTE_COMPARISON_ALERT` | ERP Supplier Quote Received -> Comparison Alert | `SUPPLIER_QUOTE_RECEIVED` | Alerts Purchase Manager when a vendor submits a quote. |
| `PURCHASE_ORDER_APPROVAL_FLOW` | ERP Purchase Order -> High-Value Approval Flow | `PURCHASE_ORDER_CREATED` | Routes high-value POs (`> 100000`) to Purchase Manager approval. |
| `GOODS_RECEIPT_STOCK_NOTIFY` | ERP Goods Receipt -> Inventory & Billing Match Alert | `GOODS_RECEIPT_POSTED` | Notifies Inventory, Purchase, and Accounts that GRN is posted for 3-way match. |
| `PURCHASE_INVOICE_APPROVAL_AND_PAYMENT_ACK` | ERP Purchase Invoice -> Finance Approval Flow | `AP_INVOICE_CREATED` | Routes high-value AP Bills (`> 50000`) to Finance Manager approval; notifies Accounts for standard bills. |
| `VENDOR_PAYMENT_POSTED_ACK` | ERP Vendor Payment -> Remittance & Ledger Ack | `AP_PAYMENT_POSTED` | Sends vendor remittance confirmation and notifies Accounts & Billing. |

---

## 6. Common Edge Cases / Troubleshooting
- **AP Invoice blocked by 3-way match:** Ensure the linked PO is approved and GRN quantities cover the billed quantity in `purchases/goods-receipts`.
- **Approval stuck in `PENDING_APPROVAL`:** Verify a user with Purchase Manager / Finance Manager role is assigned in `users` / `roles`, then approve via `workflows/approvals`.
