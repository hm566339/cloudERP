# 07. Inventory Module — System Default User Manual

## 1. Module Overview
The **Inventory** module (`inventory` microservice + `ERP/src/features/inventory`) manages **Products, Categories, Units of Measure (UOM), Prices, Batches & Serials**, **Warehouses & Locations**, **Current Stock, Movements, Transfers, Reservations, Adjustments & Opening Stock**, and **Inventory Valuation & Accounting Posting**.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **5 active Inventory automation templates** in the `Inventory` folder.
  - Cross-service integration endpoints automatically reserve, deduct, or receive stock when Sales Delivery Challans (`DeliveryChallanIntegrationController`), Purchase GRNs/Invoices (`PurchaseInvoiceIntegrationController`), or Manufacturing Material Consumption/Output (`ProductionStockOutIntegrationController`, `ProductionStockInIntegrationController`) are posted.
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing Inventory workflows to existing companies and upgrades unmodified system clones.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| Inventory Dashboard | `Inventory Management → Dashboard` | `inventory/dashboard` | `INVENTORY` (`DASHBOARD:READ`) |
| Products | `Products → Products` | `inventory/products` | `PRODUCTS` (`READ`) |
| Categories / UOM / Prices | `Products → Categories / Units of Measure / Product Prices` | `inventory/product-categories`, `inventory/unit-of-measures`, `inventory/product-prices` | `PRODUCT_CATEGORIES`, `UNIT_OF_MEASURES`, `PRODUCT_PRICES` |
| Batches & Serials | `Products → Product Batches / Product Serials` | `inventory/product-batches`, `inventory/product-serials` | `PRODUCT_BATCHES`, `PRODUCT_SERIALS` |
| Warehouses & Locations | `Warehouses → Warehouses / Warehouse Locations` | `inventory/warehouses`, `inventory/warehouse-locations` | `WAREHOUSES`, `WAREHOUSE_LOCATIONS` |
| Current Stock & Movements | `Stock Operations → Current Stock / Stock Movements` | `inventory/stock`, `inventory/stock-movements` | `STOCK`, `STOCK_MOVEMENTS` |
| Stock Transfers | `Stock Operations → Stock Transfers` | `inventory/stock-transfers` | `STOCK_TRANSFERS` (`READ`) |
| Stock Reservations | `Stock Operations → Stock Reservations` | `inventory/stock-reservations` | `STOCK_RESERVATIONS` (`READ`) |
| Stock Adjustments | `Stock Operations → Stock Adjustments` | `inventory/stock-adjustments` | `STOCK_ADJUSTMENTS` (`READ`) |
| Opening Stock | `Stock Operations → Opening Stock` | `inventory/opening-stock` | `OPENING_STOCK` (`READ`) |
| Valuation / Reports / Posting | `Inventory Control` | `inventory/valuations`, `inventory/reports`, `inventory/inventory-posting` | `INVENTORY_VALUATION`, `INVENTORY_REPORTS`, `INVENTORY_POSTING` |

---

## 4. Step-by-Step User Workflows

### 4.1 Product, Warehouse & Opening Stock Setup
1. Create UOMs (`inventory/unit-of-measures`), Categories (`inventory/product-categories`), and Products (`inventory/products`).
2. Create Warehouses (`inventory/warehouses`) and bin/rack Locations (`inventory/warehouse-locations`).
3. Record initial balances in `inventory/opening-stock` (`OpeningStockManagement`) and post (`OPENING_STOCK_POSTED`).

### 4.2 Stock Transfers, Reservations & Adjustments
1. **Stock Transfers** (`inventory/stock-transfers`): Move stock between source and destination warehouses (`STOCK_TRANSFER_CREATED`). High-quantity/high-value transfers route to Warehouse Manager approval.
2. **Stock Reservations** (`inventory/stock-reservations`): Hold stock for Sales Orders (`STOCK_RESERVATION_CREATED`); shortfalls alert Warehouse & Inventory Managers.
3. **Stock Adjustments** (`inventory/stock-adjustments`): Record damage, loss, or cycle-count variances (`STOCK_ADJUSTMENT_SUBMITTED`). High-value or damage/loss adjustments route to Inventory Manager approval.

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event | Default Behavior |
|---|---|---|---|
| `OPENING_STOCK_POSTED_NOTIFY` | Inventory Opening Stock -> Posting & Ledger Alert | `OPENING_STOCK_POSTED` | Notifies Inventory Manager and Accounts & Billing when opening stock is posted. |
| `STOCK_RESERVATION_CREATED` / `INVENTORY_STOCK_RESERVATION_FLOW` | Inventory Stock Reservation -> Hold & Shortfall Alert | `STOCK_RESERVATION_CREATED` | Alerts Warehouse & Inventory Managers on stock shortfalls or confirms reservation. |
| `INVENTORY_STOCK_TRANSFER_APPROVAL` | Inventory Stock Transfer -> Warehouse Approval Flow | `STOCK_TRANSFER_CREATED` | Routes high-quantity/value transfers to Warehouse Manager approval; notifies standard transfers. |
| `INVENTORY_STOCK_ADJUSTMENT_APPROVAL` | Inventory Stock Adjustment -> Damage/Loss & Value Approval | `STOCK_ADJUSTMENT_SUBMITTED` | Routes high-value or damage/loss adjustments to Inventory Manager approval; logs standard adjustments. |
| `INVENTORY_POSTING_AUDIT_FLOW` | Inventory Posting -> Accounting & Audit Notification | `INVENTORY_POSTING_COMPLETED` | Sends audit notifications to Accounts & Inventory when stock movements post to accounting. |

---

## 6. Common Edge Cases / Troubleshooting
- **Cannot transfer or dispatch stock:** Check `inventory/stock` for `availableQuantity` vs `reservedQuantity`. Reserved stock cannot be transferred until the reservation is released.
- **Inventory period locked:** Verify `InventoryPeriodManagement` has an open period for the transaction date.
