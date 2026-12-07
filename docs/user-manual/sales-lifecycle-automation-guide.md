# Mark2 ERP — Sales Lifecycle & Automation Guide

This guide documents the complete 6-stage **Sales** pipeline in Mark2 ERP (`account-main`, `workflow-service`, `inventory`, and `ERP/src/features/sales`):

1. **Quotations**
2. **Proforma Invoices (PI)**
3. **Sales Orders (SO)**
4. **Delivery Challans (DC)**
5. **Sales Invoices**
6. **Receipt Vouchers**

---

## End-to-End Sales Pipeline Flowchart

```mermaid
flowchart LR
    Q["1. Quotation (QUOTATION_CREATED)"] -->|"Amount > 50,000 or Discount > 10%"| QA["Sales Manager Approval"]
    Q -->|"Standard Value & Discount"| QS["Send / Accept Quotation"]
    QA -->|Approved| QA_AUTO["QUOTATION_APPROVED -> Unlocked for PI"]
    QA -->|Rejected| QR["QUOTATION_REJECTED -> Revise Quote"]
    QA_AUTO --> PI["2. Proforma Invoice (PROFORMA_INVOICE_CREATED)"]
    QS --> PI
    PI -->|"Amount > 100,000"| PIA["Finance Manager Approval"]
    PI -->|"<= 100,000"| SO["3. Sales Order (SALES_ORDER_CREATED)"]
    PIA -->|Approved| SO
    SO -->|"Stock Check + Amount > 100,000"| SOA["Sales Manager Approval"]
    SO -->|"Stock OK & <= 100,000"| SOC["Ready for Dispatch"]
    SOA -->|Approved| SO_INV["SALES_ORDER_APPROVED -> Auto Draft Sales Invoice"]
    SOC --> DC["4. Delivery Challan (DELIVERY_CHALLAN_CONFIRMED)"]
    DC -->|"Deducts Warehouse Stock"| SI["5. Sales Invoice (SALES_INVOICE_POSTED)"]
    SO_INV --> SI
    SI -->|"Customer & Ledger Alert"| RV["6. Receipt Voucher (PAYMENT_RECEIVED)"]
```

### How System Defaults Behave
- All 9 Sales automation workflows are seeded in the **`Sales`** folder by `SystemAdminAutomationTemplateServiceImpl.seedBuiltInTemplatesIfMissing()` and cloned into every new company.
- **Pipeline Guards (`SalesPipelineGuard`):** Downstream documents cannot be created if an upstream document is still `DRAFT`, `PENDING_APPROVAL`, `CHANGES_REQUESTED`, `REJECTED`, `CANCELLED`, or `EXPIRED`, or if its `workflow-service` transaction is blocking (`PENDING`, `IN_PROGRESS`, `REJECTED`, `CHANGES_REQUESTED`, `RETURNED`, `CANCELLED`).

---

## Stage 1: Quotations
**Route:** `/company/:companyId/accounts/transactions/quotations` (`QuotationsPage`, `QuotationFormModal`)  
**Backend DTOs:** `QuotationCreateRequest`, `QuotationItemRequest`

### Creation Inputs (Form / API / DTO Fields)
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `customerId` | **Yes** | `@NotNull` — Customer UUID in same company |
| `quotationDate` | **Yes** | `@NotNull`, `@PastOrPresent` |
| `validUntil` | **Yes** | `@NotNull` — Expiry date (must not be expired on PI/SO conversion) |
| `placeOfSupplyStateId` | **Yes** | `@NotNull` — GST State UUID for CGST/SGST vs IGST |
| `items` | **Yes** | `@NotEmpty`, 1–100 `QuotationItemRequest` rows |
| `quotationNumber` | Optional | Auto-generated if omitted; pattern `^[A-Z0-9/-]*$` (max 50) |
| `deliveryAddressId` / `newDeliveryAddress` | Optional | Existing address UUID or inline `CustomerAddressRequest` (+ `saveNewDeliveryAddress`) |
| `referenceNumber` | Optional | Customer RFQ / external ref (max 100 chars) |
| `quotationCurrency` / `exchangeRate` | Optional | 3-letter uppercase ISO code; `exchangeRate > 0` |
| `freightCharges` / `otherCharges` | Optional | `@PositiveOrZero` |
| `paymentTermId` / `paymentTerms`, `deliveryTermId` / `deliveryTerms`, `warrantyTermId` | Optional | Master term IDs or free-text terms |

**Line-Item Fields (`QuotationItemRequest`):**
- **Required:** `hsnSacCode` (max 15), `quantity` (`> 0`), `unitPrice` (`>= 0`).
- **Optional:** `itemId`, `itemName`, `description`, `unit`, `discountPercent` (`0.00–100.00`), `notes`.

### Stage Automations & Triggers
- **`QUOTATION_APPROVAL_AND_PI_FLOW`** (Trigger: `QUOTATION_CREATED`):
  - Evaluates `$trigger.amount > 50000 || $trigger.discountPct > 10`.
  - If **True:** Routes to `SALES_MANAGER` approval (`erp:approval:submit`, `moduleName: SALES`, `documentType: QUOTATION`).
  - If **False:** Dispatches Company Chat & Bell notifications.
- **`QUOTATION_APPROVED_AUTO_PI`** (Trigger: `QUOTATION_APPROVED`): Notifies Sales & Accounts that the quote is unlocked for Proforma Invoice transfer.
- **`QUOTATION_REJECTED_REVISE_NOTIFY`** (Trigger: `QUOTATION_REJECTED`): Alerts creator with rejection reason to revise.
- **Guards (`SalesPipelineGuard`):** `assertQuotationReadyToSend` blocks sending if workflow approval is pending; `assertQuotationReadyForTransfer` requires `ACCEPTED` or `CUSTOMER_ACCEPTED` and `validUntil >= today`.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Create Quotation (Customer, Date, Valid Until, GST State, Line Items)"] --> B{"Total > 50,000 OR Discount > 10%?"}
    B -- Yes --> C["Pending Sales Manager Approval"]
    B -- No --> D["Ready to Send to Customer"]
    C -- Approved --> D
    C -- Rejected --> E["Alert Sales Rep -> Revise Quotation"]
    D --> F["Customer Accepts (ACCEPTED / CUSTOMER_ACCEPTED)"]
    F --> G["Unlocked for Proforma Invoice (PI)"]
```

---

## Stage 2: Proforma Invoices (PI)
**Route:** `/company/:companyId/accounts/transactions/proforma-invoices` (`ProformaInvoicesPage`, `PIConversionFormModal`, `ProformaInvoiceFormModal`)  
**Backend DTOs:** `PIConversionRequest` (from Quotation) or `ProformaInvoiceDirectCreateRequest` (direct)

### Creation Inputs
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `piDate` | **Yes** | `@NotNull` — PI generation date |
| `piValidTill` | **Yes** | `@NotNull` — PI validity expiry date |
| `customerId` *(Direct only)* | **Yes** *(Direct)* | Inherited from Quotation during conversion |
| `items` *(Direct only)* | **Yes** *(Direct)* | `DirectPIItemRequest` list; copied from Quotation on conversion |
| `advanceRequired` | Optional | Boolean, defaults to `false` |
| `advanceAmount` | Optional | `@DecimalMin("0.0")` — Cannot exceed grand total |
| `bankAccountId` | Optional | Bank Account UUID for expected payment |
| `paymentCondition` | Optional | Notes / payment conditions |
| `paymentMode`, `receivableAccountId`, `receiptAccountId` | Optional | Required if recording/auto-creating an advance receipt at PI creation |
| `paymentTermId`, `termsConditionId`, `deliveryTerms`, `notes` | Optional | Terms and remarks *(Direct create)* |

### Stage Automations & Triggers
- **`PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF`** (Trigger: `PROFORMA_INVOICE_CREATED`):
  - Evaluates `$trigger.amount > 100000`.
  - If **True:** Submits for `FINANCE_MANAGER` approval (`moduleName: ACCOUNT`, `documentType: PROFORMA_INVOICE`).
  - If **False:** Notifies Sales that PI is ready for Sales Order conversion.
- **Guards (`SalesPipelineGuard.assertProformaInvoiceReadyForSalesOrder`):** Only `CONFIRMED`, `APPROVED`, `PARTIALLY_PAID`, or `PAID` PIs (with non-blocking workflow and valid upstream Quotation) can convert to a Sales Order.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Convert Approved Quotation or Create Direct PI"] --> B["Enter PI Date, Valid Till & Optional Advance Terms"]
    B --> C{"Grand Total > 100,000?"}
    C -- Yes --> D["Pending Finance Manager Approval"]
    C -- No --> E["PI Confirmed / Ready for Sales Order"]
    D -- Approved --> E
    D -- Rejected --> F["Blocked from SO Conversion"]
```

---

## Stage 3: Sales Orders (SO)
**Route:** `/company/:companyId/accounts/transactions/sales-orders` (`SalesOrdersPage`, `SalesOrderFromPiModal`, `SalesOrderFormModal`)  
**Backend DTOs:** `SOConversionRequest`, `SOItemConversionRequest`

### Creation Inputs
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `soDate` | **Yes** | `@NotNull` — Sales Order date |
| `items` | **Yes** | `@NotEmpty` — `SOItemConversionRequest` list (`piItemId` + `quantity`) |

### Stage Automations & Triggers
- **`SALES_ORDER_APPROVAL_AND_STOCK_CHECK`** (Trigger: `SALES_ORDER_CREATED`):
  1. Checks inventory availability (`primarySku` + `warehouseId`).
  2. Evaluates `$trigger.amount > 100000`.
  3. If **True:** Submits for `SALES_MANAGER` approval (`moduleName: SALES`, `documentType: SALES_ORDER`).
  4. If **False:** Sends Sales Order Confirmed email/notification (ready for dispatch).
- **`SALES_ORDER_APPROVED_AUTO_INVOICE`** (Trigger: `SALES_ORDER_APPROVED`):
  - Automatically generates a **draft Sales Invoice** in `account-main` and notifies Accounts & Billing.
- **Guards (`SalesPipelineGuard.assertSalesOrderReadyForInvoice`):** Only `CONFIRMED`, `APPROVED`, or `COMPLETED` Sales Orders (with non-blocking workflow and valid upstream PI/Quotation) can be invoiced.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Convert PI to Sales Order (SO Date + Item Quantities)"] --> B["Automated Stock Availability Check"]
    B --> C{"SO Amount > 100,000?"}
    C -- Yes --> D["Pending Sales Manager Approval"]
    C -- No --> E["SO Confirmed -> Ready for Dispatch"]
    D -- Approved --> F["SALES_ORDER_APPROVED -> Auto-Creates Draft Sales Invoice"]
    E --> G["Proceed to Delivery Challan"]
    F --> G
```

---

## Stage 4: Delivery Challans (DC)
**Route:** `/company/:companyId/accounts/transactions/delivery-challans` (`DeliveryChallansPage`, `DeliveryChallanFromSoModal`, `DeliveryChallanConfirmModal`)  
**Backend DTO:** `DcConversionRequest` (`DcConversionItemRequest`)

### Creation Inputs
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `sourceSalesOrderId` | **Yes** | `@NotNull` — Must be a `CONFIRMED` Sales Order |
| `warehouseId` | **Yes** | `@NotNull` — Dispatching Warehouse UUID |
| `items` | Optional | Partial dispatch list (`sourceSalesOrderItemId`, optional `warehouseLocationId`, `quantityToDispatch > 0`). If omitted/empty, converts all remaining open SO quantities. |

### Stage Automations & Triggers
- **Inventory Deduction:** Confirming dispatch (`DeliveryChallanConfirmModal`) calls `inventory` (`DeliveryChallanIntegrationController`) to deduct physical stock from the selected warehouse/location.
- **`DELIVERY_CHALLAN_DISPATCH_NOTIFY`** (Trigger: `DELIVERY_CHALLAN_CONFIRMED`): Notifies the customer and Accounts & Billing that goods have been dispatched.
- **Guards (`SalesPipelineGuard.assertDeliveryChallanReadyForInvoice`):** Verifies DC status and upstream SO/PI/Quotation chain before invoicing.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Select Confirmed Sales Order & Dispatch Warehouse"] --> B["Full Remaining Qty or Partial Item Quantities"]
    B --> C["Confirm Delivery Challan"]
    C --> D["Inventory Service Deducts Stock"]
    D --> E["DELIVERY_CHALLAN_CONFIRMED -> Notify Customer & Accounts"]
    E --> F["Ready for Sales Invoice"]
```

---

## Stage 5: Sales Invoices
**Route:** `/company/:companyId/accounts/transactions/sales-invoices` (`SalesInvoices`, `InvoiceFormModal`, `SalesInvoiceDetails`)  
**Backend DTOs:** `SalesInvoiceRequest`, `SalesInvoiceItemRequest`

### Creation Inputs
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `customerId` | **Yes** | `@NotNull` — Customer UUID in same company |
| `invoiceDate` | **Yes** | `@NotNull`, `@PastOrPresent` |
| `dueDate` | **Yes** | `@NotNull` — Must be `>= invoiceDate` |
| `placeOfSupplyStateId` | **Yes** | `@NotNull` — GST State UUID |
| `items` | **Yes** | `@NotEmpty`, 1–100 `SalesInvoiceItemRequest` rows |
| `invoiceNumber` | Optional | Auto-generated if omitted (`^[A-Z0-9/-]*$`, max 50) |
| `sourceSalesOrderId` / `sourceDeliveryChallanId` | Optional | Links invoice to upstream SO or DC |
| `invoiceCurrency` / `exchangeRate` | Optional | Defaults to company base currency |
| `freightCharges` / `otherCharges` | Optional | `@PositiveOrZero`, default `0` |
| `receivedAmount` | Optional | `@DecimalMin("0.0000")`, default `0` |
| `paymentTermId`, `termsConditionId`, `deliveryTerms`, `notes` | Optional | Terms and remarks |

*(Subtotal, GST tax, grand total, and outstanding balance are calculated server-side.)*

### Stage Automations & Triggers
- **Auto-Draft from SO:** `SALES_ORDER_APPROVED_AUTO_INVOICE` creates a draft Sales Invoice when a Sales Order is approved.
- **`SALES_INVOICE_POSTED_CUSTOMER_SEND`** (Trigger: `SALES_INVOICE_POSTED`): Posts GL entries, updates customer receivable balance, and dispatches posted invoice notification to the customer and Accounts & Billing.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Open Auto-Draft Invoice or Create from SO / DC / Direct"] --> B["Verify Dates, GST Place of Supply & Line Items"]
    B --> C["Post Sales Invoice"]
    C --> D["GL Journal & Customer Receivable Posted"]
    D --> E["SALES_INVOICE_POSTED -> Send Invoice to Customer & Accounts"]
    E --> F["Awaiting Receipt Voucher"]
```

---

## Stage 6: Receipt Vouchers
**Route:** `/company/:companyId/accounts/transactions/receipt-vouchers` (`ReceiptVouchers`, `ReceiptVoucherDetails`, `PartialPaymentModal`, `AdvancePaymentModal`)  
**Backend DTOs:** `ReceiptVoucherRequest`, `ReceiptVoucherAllocationRequest`

### Creation Inputs
| Field | Required | Validation / Default / Notes |
|---|---|---|
| `customerId` | **Yes** | `@NotNull` — Customer UUID |
| `bankAccountId` | **Yes** | `@NotNull` — Bank account receiving funds |
| `receiptDate` | **Yes** | `@NotNull` |
| `receiptAmount` | **Yes** | `@NotNull`, `@Positive` (15 int, 4 dec) |
| `paymentMode` | **Yes** | `@NotNull` (`PaymentMode` enum) |
| `receivableAccountId` | **Yes** | `@NotNull` — AR GL Account UUID |
| `receiptAccountId` | **Yes** | `@NotNull` — Bank/Cash GL Account UUID |
| `allocations` | **Yes** | `@NotEmpty` — `ReceiptVoucherAllocationRequest` list mapping to Sales Invoices |
| `receiptNo` / `referenceNo` / `remarks` | Optional | Auto-generated voucher no; UTR/cheque ref; notes |

### Stage Automations & Triggers
- **`RECEIPT_VOUCHER_PAYMENT_ACK`** (Trigger: `PAYMENT_RECEIVED`): Sends payment receipt acknowledgment to the customer and notifies Accounts & Billing when the Receipt Voucher is posted and allocated.

### Client-Friendly Flowchart
```mermaid
flowchart TD
    A["Select Customer & Open Sales Invoices"] --> B["Enter Receipt Date, Amount, Payment Mode & Bank/AR GL Accounts"]
    B --> C["Allocate Receipt Across Invoices"]
    C --> D["Post Receipt Voucher"]
    D --> E["Invoice Outstanding Reduced & Bank GL Updated"]
    E --> F["PAYMENT_RECEIVED -> Send Customer Payment Acknowledgment"]
```
