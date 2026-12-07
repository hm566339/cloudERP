# 06. GST Module — System Default User Manual

## 1. Module Overview
The **GST** module (`account-main` GST masters & reporting + `ERP/src/features/gst-reports` & `ERP/src/features/finance/pages/Gst*`) handles Indian GST compliance: **GST Master & Registrations**, **GST State Profiles**, **GST Slabs**, **HSN/SAC Masters**, **E-Invoice**, **GSTR-1**, **GSTR-3B**, **HSN Summary**, **ITC Report**, **GSTR-2B Reconciliation**, and **Export Reports**.

---

## 2. System Default Behavior
- **New Organization / Company:**
  - `workflow-service` provisions **3 active GST automation templates** in the `GST` folder:
    - Monthly GSTR-1 & GSTR-3B filing reminder (10th of each month at 09:00 IST).
    - Monthly GSTR-2B, ITC & HSN reconciliation reminder (14th of each month at 10:00 IST).
    - Real-time GSTR-2B reconciliation discrepancy alert (`GSTR2B_RECONCILIATION_COMPLETED`).
- **Sync to All Companies:**
  - `syncAllCompanies` provisions missing GST compliance workflows to existing companies and upgrades unmodified clones.

---

## 3. Key Screens & Navigation

| Screen | Sidebar Label | Route (under `/company/:companyId/`) | Feature / Permission |
|---|---|---|---|
| GST Master | `Accounts → Tax → GST Master` | `accounts/tax/gst-master` | `GST_MASTER` (`READ`) |
| GST Slabs | `Accounts → Tax → GST Slabs` | `accounts/masters/gst-slabs` | `GST_SLABS` (`READ`) |
| HSN / SAC | `Accounts → Tax → HSN / SAC` | `accounts/masters/hsn-sac` | `HSN_SAC` (`READ`) |
| GST Reports Hub | `Accounts → Reports → GST Reports` | `accounts/reports/gst` | `GST_REPORTS` (`READ`) |
| GSTR-1 | `GST Reports → GSTR-1` | `accounts/reports/gst/gstr1` | `GST_REPORTS` (`READ`) |
| GSTR-3B | `GST Reports → GSTR-3B` | `accounts/reports/gst/gstr3b` | `GST_REPORTS` (`READ`) |
| HSN Summary | `GST Reports → HSN Summary` | `accounts/reports/gst/hsn-summary` | `GST_REPORTS` (`READ`) |
| ITC Report | `GST Reports → ITC Report` | `accounts/reports/gst/itc` | `GST_REPORTS` (`READ`) |
| GSTR-2B | `GST Reports → GSTR-2B` | `accounts/reports/gst/gstr2b` | `GST_REPORTS` (`READ`) |
| Export Reports | `GST Reports → Export Reports` | `accounts/reports/gst/export` | `GST_REPORTS` (`EXPORT`) |

---

## 4. Step-by-Step User Workflows

### 4.1 Configure Tax Masters
1. Open `accounts/tax/gst-master` (`GstMaster` / `GstRegistrations` / `GstStateMaster`) to configure the company's GSTIN and state profile.
2. Verify tax slabs in `accounts/masters/gst-slabs` (`GstSlabs`) and product/service codes in `accounts/masters/hsn-sac` (`HsnSac`).

### 4.2 Monthly GSTR-1, GSTR-3B & GSTR-2B Reconciliation
1. Review outward supplies in `accounts/reports/gst/gstr1` (`Gstr1Page`) and HSN breakdown in `hsn-summary` (`HsnSummaryPage`).
2. Review Input Tax Credit in `accounts/reports/gst/itc` (`ItcPage`) and upload/reconcile vendor invoices in `gstr2b` (`Gstr2bHistoryPage`).
3. Verify net tax payable in `accounts/reports/gst/gstr3b` (`Gstr3bPage`) and download filing packs from `accounts/reports/gst/export` (`ExportReportsPage`).

---

## 5. Automation & Approval Touchpoints (`workflow-service`)

| Template Key | Workflow Name | Trigger Event / Schedule | Default Behavior |
|---|---|---|---|
| `GST_GSTR1_GSTR3B_FILING_REMINDER` | GST GSTR-1 & GSTR-3B Monthly Filing Reminder | Schedule (`0 9 10 * *`, `Asia/Kolkata`) | Enriched with live Output GST, Available ITC, and Net GST Payable to remind Finance/Accountant to file GSTR-1 & GSTR-3B. |
| `GST_GSTR2B_ITC_HSN_RECON_FLOW` | GST GSTR-2B, ITC & HSN Reconciliation Flow | Schedule (`0 10 14 * *`, `Asia/Kolkata`) | Reminds Finance/Accountant to reconcile GSTR-2B vs ITC Report, verify HSN Summary, and prepare Export Returns. |
| `GST_GSTR2B_DISCREPANCY_ALERT` | GST GSTR-2B Reconciliation Discrepancy Alert | `GSTR2B_RECONCILIATION_COMPLETED` | Alerts Finance Manager and Accountant when GSTR-2B reconciliation finds mismatched or missing purchase invoices. |

---

## 6. Common Edge Cases / Troubleshooting
- **CGST/SGST vs IGST mismatch on invoices:** Verify the company's `GstStateProfile` and the Customer/Vendor's state code match/differ as expected for intra-state vs inter-state supply.
- **Export Reports button disabled or hidden:** Ensure the user's role has `GST_REPORTS:EXPORT` permission (not just `READ`).
