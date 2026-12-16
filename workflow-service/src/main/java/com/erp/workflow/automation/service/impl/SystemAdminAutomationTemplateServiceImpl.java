package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.dto.request.SystemAdminTemplateFolderRequest;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateRequest;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.SystemAdminTemplateFolderResponse;
import com.erp.workflow.automation.dto.response.SystemTemplateSyncResultResponse;
import com.erp.workflow.automation.entity.AutomationTemplateFolder;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationTemplateFolderRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.service.SystemAdminAutomationTemplateService;
import com.erp.workflow.dto.sso.CompanyRoleMappingDto;
import com.erp.workflow.entity.WorkflowDefinition;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import com.erp.workflow.repository.WorkflowDefinitionRepository;
import com.erp.workflow.security.sso.SsoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
public class SystemAdminAutomationTemplateServiceImpl implements SystemAdminAutomationTemplateService {

    public static final String KEY_QUOTATION_APPROVAL_FLOW = "QUOTATION_APPROVAL_AND_PI_FLOW";
    public static final String KEY_QUOTATION_APPROVED_AUTO_PI = "QUOTATION_APPROVED_AUTO_PI";
    public static final String KEY_QUOTATION_REJECTED_REVISE_NOTIFY = "QUOTATION_REJECTED_REVISE_NOTIFY";
    public static final String KEY_SALES_ORDER_APPROVED_AUTO_INVOICE = "SALES_ORDER_APPROVED_AUTO_INVOICE";
    public static final String KEY_SALES_ORDER_APPROVAL_AND_STOCK_CHECK = "SALES_ORDER_APPROVAL_AND_STOCK_CHECK";
    public static final String KEY_PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF = "PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF";
    public static final String KEY_DELIVERY_CHALLAN_DISPATCH_NOTIFY = "DELIVERY_CHALLAN_DISPATCH_NOTIFY";
    public static final String KEY_SALES_INVOICE_POSTED_CUSTOMER_SEND = "SALES_INVOICE_POSTED_CUSTOMER_SEND";
    public static final String KEY_RECEIPT_VOUCHER_PAYMENT_ACK = "RECEIPT_VOUCHER_PAYMENT_ACK";

    // Purchase System Default Workflow Keys
    public static final String KEY_PURCHASE_REQUISITION_APPROVAL = "PURCHASE_REQUISITION_APPROVAL";
    public static final String KEY_RFQ_DISPATCH_AND_QUOTE_ALERT = "RFQ_DISPATCH_AND_QUOTE_ALERT";
    public static final String KEY_SUPPLIER_QUOTE_COMPARISON_ALERT = "SUPPLIER_QUOTE_COMPARISON_ALERT";
    public static final String KEY_PURCHASE_ORDER_APPROVAL_FLOW = "PURCHASE_ORDER_APPROVAL_FLOW";
    public static final String KEY_GOODS_RECEIPT_STOCK_NOTIFY = "GOODS_RECEIPT_STOCK_NOTIFY";
    public static final String KEY_PURCHASE_INVOICE_APPROVAL_AND_PAYMENT_ACK = "PURCHASE_INVOICE_APPROVAL_AND_PAYMENT_ACK";
    public static final String KEY_VENDOR_PAYMENT_POSTED_ACK = "VENDOR_PAYMENT_POSTED_ACK";

    // Expenses System Default Workflow Keys
    public static final String KEY_EXPENSE_REQUEST_APPROVAL_FLOW = "EXPENSE_REQUEST_APPROVAL_FLOW";
    public static final String KEY_EXPENSE_REQUEST_REJECTED_NOTIFY = "EXPENSE_REQUEST_REJECTED_NOTIFY";
    public static final String KEY_EXPENSE_APPROVED_FINANCE_NOTIFY = "EXPENSE_APPROVED_FINANCE_NOTIFY";
    public static final String KEY_REIMBURSEMENT_APPROVAL_AND_PAYOUT_NOTIFY = "REIMBURSEMENT_APPROVAL_AND_PAYOUT_NOTIFY";

    // Accounts / Ledger System Default Workflow Keys
    public static final String KEY_CREDIT_NOTE_APPROVAL_FLOW = "CREDIT_NOTE_APPROVAL_FLOW";
    public static final String KEY_DEBIT_NOTE_APPROVAL_FLOW = "DEBIT_NOTE_APPROVAL_FLOW";
    public static final String KEY_JOURNAL_ENTRY_POSTED_ALERT = "JOURNAL_ENTRY_POSTED_ALERT";
    public static final String KEY_MONTHLY_FINANCIAL_STATEMENT_DIGEST = "MONTHLY_FINANCIAL_STATEMENT_DIGEST";

    // GST Compliance System Default Workflow Keys
    public static final String KEY_GST_GSTR1_GSTR3B_FILING_REMINDER = "GST_GSTR1_GSTR3B_FILING_REMINDER";
    public static final String KEY_GST_GSTR2B_ITC_HSN_RECON_FLOW = "GST_GSTR2B_ITC_HSN_RECON_FLOW";
    public static final String KEY_GST_GSTR2B_DISCREPANCY_ALERT = "GST_GSTR2B_DISCREPANCY_ALERT";

    // Inventory Management System Default Workflow Keys
    public static final String KEY_OPENING_STOCK_POSTED_NOTIFY = "OPENING_STOCK_POSTED_NOTIFY";
    public static final String KEY_INVENTORY_STOCK_RESERVATION_FLOW = "INVENTORY_STOCK_RESERVATION_FLOW";
    public static final String KEY_INVENTORY_STOCK_TRANSFER_APPROVAL = "INVENTORY_STOCK_TRANSFER_APPROVAL";
    public static final String KEY_INVENTORY_STOCK_ADJUSTMENT_APPROVAL = "INVENTORY_STOCK_ADJUSTMENT_APPROVAL";
    public static final String KEY_INVENTORY_POSTING_AUDIT_FLOW = "INVENTORY_POSTING_AUDIT_FLOW";

    // Sales & CRM System Default Workflow Keys
    public static final String KEY_CRM_LEAD_CREATED_ASSIGN_ALERT = "CRM_LEAD_CREATED_ASSIGN_ALERT";
    public static final String KEY_CRM_OPPORTUNITY_WON_NOTIFY = "CRM_OPPORTUNITY_WON_NOTIFY";
    public static final String KEY_CRM_TASK_FOLLOWUP_ALERT = "CRM_TASK_FOLLOWUP_ALERT";
    public static final String KEY_CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT = "CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT";
    public static final String KEY_CRM_OPPORTUNITY_STAGE_FOLLOWUP = "CRM_OPPORTUNITY_STAGE_FOLLOWUP";
    public static final String KEY_CRM_NEW_LEAD_INSTANT_FOLLOWUP = "CRM_NEW_LEAD_INSTANT_FOLLOWUP";
    public static final String KEY_CRM_HOT_LEAD_PRIORITY_ALERT = "CRM_HOT_LEAD_PRIORITY_ALERT";
    public static final String KEY_CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP = "CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP";
    public static final String KEY_CRM_LEAD_CONVERTED_KICKOFF = "CRM_LEAD_CONVERTED_KICKOFF";
    public static final String KEY_CRM_INTEGRATION_SYNC_FAILURE_ALERT = "CRM_INTEGRATION_SYNC_FAILURE_ALERT";
    public static final String KEY_CRM_INBOUND_CHANNEL_LEAD_INTAKE = "CRM_INBOUND_CHANNEL_LEAD_INTAKE";

    // Manufacturing System Default Workflow Keys
    public static final String KEY_MFG_PRODUCTION_ORDER_APPROVAL_AND_NOTIFY = "MFG_PRODUCTION_ORDER_APPROVAL_AND_NOTIFY";
    public static final String KEY_MFG_BOM_APPROVED_NOTIFY = "MFG_BOM_APPROVED_NOTIFY";
    public static final String KEY_MFG_MATERIAL_CONSUMPTION_ALERT = "MFG_MATERIAL_CONSUMPTION_ALERT";
    public static final String KEY_MFG_BATCH_QUALITY_HOLD_ALERT = "MFG_BATCH_QUALITY_HOLD_ALERT";
    public static final String KEY_MFG_JOB_CARD_AND_WIP_COMPLETION_NOTIFY = "MFG_JOB_CARD_AND_WIP_COMPLETION_NOTIFY";

    // HR & Payroll System Default Workflow Keys
    public static final String KEY_HR_LEAVE_REQUESTED = "HR_LEAVE_REQUESTED";
    public static final String KEY_HR_LEAVE_DECISION_RECORDED = "HR_LEAVE_DECISION_RECORDED";
    public static final String KEY_HR_ATTENDANCE_ANOMALY_DETECTED = "HR_ATTENDANCE_ANOMALY_DETECTED";
    public static final String KEY_HR_PAYROLL_CALCULATED = "HR_PAYROLL_CALCULATED";
    public static final String KEY_HR_PAYROLL_FINALIZED = "HR_PAYROLL_FINALIZED";

    private final AutomationWorkflowRepository workflowRepository;
    private final AutomationWorkflowVersionRepository versionRepository;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean builtInSeeded = new AtomicBoolean(false);

    @Autowired(required = false)
    private SsoService ssoService;

    @Autowired(required = false)
    private WorkflowDefinitionRepository workflowDefinitionRepository;

    @Autowired(required = false)
    private AutomationTemplateFolderRepository templateFolderRepository;

    @Autowired
    public SystemAdminAutomationTemplateServiceImpl(
            AutomationWorkflowRepository workflowRepository,
            AutomationWorkflowVersionRepository versionRepository,
            ObjectMapper objectMapper) {
        this.workflowRepository = workflowRepository;
        this.versionRepository = versionRepository;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public void setSsoService(SsoService ssoService) {
        this.ssoService = ssoService;
    }

    public void setWorkflowDefinitionRepository(WorkflowDefinitionRepository workflowDefinitionRepository) {
        this.workflowDefinitionRepository = workflowDefinitionRepository;
    }

    public void setTemplateFolderRepository(AutomationTemplateFolderRepository templateFolderRepository) {
        this.templateFolderRepository = templateFolderRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            ensureDefaultFoldersSeeded();
            seedBuiltInTemplatesIfMissing();
        } catch (Exception ex) {
            log.warn("Built-in SystemAdmin automation template seed deferred/skipped: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void seedBuiltInTemplatesIfMissing() {
        seedBuiltInTemplate(
                KEY_QUOTATION_APPROVAL_FLOW,
                "ERP Quotation Approval & PI Flow",
                "Evaluates newly created quotations, routes high-value or high-discount quotes to Sales Manager approval, and dispatches Company Chat & Bell Notifications.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"QUOTATION_CREATED\",\"eventType\":\"QUOTATION_CREATED\",\"filterExpression\":\"\"}",
                buildQuotationApprovalAndPiFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_QUOTATION_APPROVED_AUTO_PI,
                "ERP Quotation Approved -> Auto Transfer to PI",
                "Listens for Quotation Manager Approval events and notifies the Sales & Accounts team that the quotation is unlocked for Proforma Invoice (PI) transfer.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"QUOTATION_APPROVED\",\"eventType\":\"QUOTATION_APPROVED\",\"filterExpression\":\"\"}",
                buildQuotationApprovedAutoPiGraph()
        );
        seedBuiltInTemplate(
                KEY_QUOTATION_REJECTED_REVISE_NOTIFY,
                "ERP Quotation Rejected -> Sales Rep Alert",
                "Listens for Quotation Rejection events, captures rejection reason and creator context, and alerts the Sales team to revise the quotation.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"QUOTATION_REJECTED\",\"eventType\":\"QUOTATION_REJECTED\",\"filterExpression\":\"\"}",
                buildQuotationRejectedReviseNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_SALES_ORDER_APPROVED_AUTO_INVOICE,
                "ERP Sales Order Approved -> Auto Draft Invoice",
                "Automatically generates a draft Sales Invoice in Account service when a Sales Order is approved and notifies Accounts & Billing.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"SALES_ORDER_APPROVED\",\"eventType\":\"SALES_ORDER_APPROVED\",\"filterExpression\":\"\"}",
                buildSalesOrderApprovedAutoInvoiceGraph()
        );
        seedBuiltInTemplate(
                KEY_SALES_ORDER_APPROVAL_AND_STOCK_CHECK,
                "ERP Sales Order -> Stock Check & Approval",
                "Checks inventory availability for newly created Sales Orders and routes high-value orders (> 100000) to Sales Manager approval.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"SALES_ORDER_CREATED\",\"eventType\":\"SALES_ORDER_CREATED\",\"filterExpression\":\"\"}",
                buildSalesOrderApprovalAndStockCheckGraph()
        );
        seedBuiltInTemplate(
                KEY_PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF,
                "ERP Proforma Invoice -> Finance Check & SO Handoff",
                "Evaluates newly created Proforma Invoices, routes high-value PIs (> 100000) to Finance Manager approval, and notifies Sales when ready for Sales Order conversion.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"PROFORMA_INVOICE_CREATED\",\"eventType\":\"PROFORMA_INVOICE_CREATED\",\"filterExpression\":\"\"}",
                buildProformaInvoiceApprovalAndSoHandoffGraph()
        );
        seedBuiltInTemplate(
                KEY_DELIVERY_CHALLAN_DISPATCH_NOTIFY,
                "ERP Delivery Challan -> Dispatch & Billing Alert",
                "Notifies customers and Accounts & Billing when a Delivery Challan is confirmed and goods are dispatched.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"DELIVERY_CHALLAN_CONFIRMED\",\"eventType\":\"DELIVERY_CHALLAN_CONFIRMED\",\"filterExpression\":\"\"}",
                buildDeliveryChallanDispatchNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_SALES_INVOICE_POSTED_CUSTOMER_SEND,
                "ERP Sales Invoice Posted -> Customer & Ledger Alert",
                "Dispatches posted Sales Invoice notification to the customer and Accounts & Billing team.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"SALES_INVOICE_POSTED\",\"eventType\":\"SALES_INVOICE_POSTED\",\"filterExpression\":\"\"}",
                buildSalesInvoicePostedCustomerSendGraph()
        );
        seedBuiltInTemplate(
                KEY_RECEIPT_VOUCHER_PAYMENT_ACK,
                "ERP Receipt Voucher -> Payment Receipt & Sales Close",
                "Sends payment receipt acknowledgment to the customer and notifies Accounts & Billing when a Receipt Voucher is posted.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"PAYMENT_RECEIVED\",\"eventType\":\"PAYMENT_RECEIVED\",\"filterExpression\":\"\"}",
                buildReceiptVoucherPaymentAckGraph()
        );

        // Purchase Lifecycle Default Workflows (folderName = "Purchase")
        seedBuiltInTemplate(
                KEY_PURCHASE_REQUISITION_APPROVAL,
                "Purchase",
                "ERP Purchase Requisition -> Approval Flow",
                "Evaluates newly created Purchase Requisitions and routes high-value requests (> 50000) to Purchase Manager approval.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"PURCHASE_REQUISITION_CREATED\",\"eventType\":\"PURCHASE_REQUISITION_CREATED\",\"filterExpression\":\"\"}",
                buildPurchaseRequisitionApprovalGraph()
        );
        seedBuiltInTemplate(
                KEY_RFQ_DISPATCH_AND_QUOTE_ALERT,
                "Purchase",
                "ERP RFQ Sent -> Procurement & Vendor Alert",
                "Notifies the Purchase & Procurement team when an RFQ is dispatched to invited vendors.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"RFQ_SENT\",\"eventType\":\"RFQ_SENT\",\"filterExpression\":\"\"}",
                buildRfqDispatchAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_SUPPLIER_QUOTE_COMPARISON_ALERT,
                "Purchase",
                "ERP Supplier Quote Received -> Comparison Alert",
                "Alerts the Purchase Manager when a vendor submits a Supplier Quote for RFQ comparison.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"SUPPLIER_QUOTE_RECEIVED\",\"eventType\":\"SUPPLIER_QUOTE_RECEIVED\",\"filterExpression\":\"\"}",
                buildSupplierQuoteComparisonAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_PURCHASE_ORDER_APPROVAL_FLOW,
                "Purchase",
                "ERP Purchase Order -> High-Value Approval Flow",
                "Evaluates newly created Purchase Orders and routes high-value POs (> 100000) to Purchase Manager approval.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"PURCHASE_ORDER_CREATED\",\"eventType\":\"PURCHASE_ORDER_CREATED\",\"filterExpression\":\"\"}",
                buildPurchaseOrderApprovalFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_GOODS_RECEIPT_STOCK_NOTIFY,
                "Purchase",
                "ERP Goods Receipt -> Inventory & Billing Match Alert",
                "Notifies Inventory, Purchase, and Accounts teams when a Goods Receipt (GRN) is posted and ready for 3-way invoice matching.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"GOODS_RECEIPT_POSTED\",\"eventType\":\"GOODS_RECEIPT_POSTED\",\"filterExpression\":\"\"}",
                buildGoodsReceiptStockNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_PURCHASE_INVOICE_APPROVAL_AND_PAYMENT_ACK,
                "Purchase",
                "ERP Purchase Invoice -> Finance Approval Flow",
                "Routes high-value AP Bills / Purchase Invoices (> 50000) to Finance Manager approval and notifies Accounts for standard bills.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"AP_INVOICE_CREATED\",\"eventType\":\"AP_INVOICE_CREATED\",\"filterExpression\":\"\"}",
                buildPurchaseInvoiceApprovalGraph()
        );
        seedBuiltInTemplate(
                KEY_VENDOR_PAYMENT_POSTED_ACK,
                "Purchase",
                "ERP Vendor Payment -> Remittance & Ledger Ack",
                "Sends vendor remittance confirmation and notifies Accounts & Billing when an AP Payment is posted.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"AP_PAYMENT_POSTED\",\"eventType\":\"AP_PAYMENT_POSTED\",\"filterExpression\":\"\"}",
                buildVendorPaymentPostedAckGraph()
        );
        seedBuiltInTemplate(
                KEY_EXPENSE_REQUEST_APPROVAL_FLOW,
                "Expenses",
                "ERP Expense Request -> Finance Approval Flow",
                "Routes high-value Expense Requests (> 25000) to Finance Manager approval and sends confirmation notifications for standard requests.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"EXPENSE_REQUEST_CREATED\",\"eventType\":\"EXPENSE_REQUEST_CREATED\",\"filterExpression\":\"\"}",
                buildExpenseRequestApprovalFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_EXPENSE_REQUEST_REJECTED_NOTIFY,
                "Expenses",
                "ERP Expense Request Rejected -> Requester Alert",
                "Notifies the requester/submitter with the rejection reason when an Expense Request is rejected.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"EXPENSE_REQUEST_REJECTED\",\"eventType\":\"EXPENSE_REQUEST_REJECTED\",\"filterExpression\":\"\"}",
                buildExpenseRequestRejectedNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_EXPENSE_APPROVED_FINANCE_NOTIFY,
                "Expenses",
                "ERP Expense Approved -> Finance & Ledger Alert",
                "Notifies Accounts & Billing when an Expense Claim is approved and posted to the general ledger.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"EXPENSE_APPROVED\",\"eventType\":\"EXPENSE_APPROVED\",\"filterExpression\":\"\"}",
                buildExpenseApprovedFinanceNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_REIMBURSEMENT_APPROVAL_AND_PAYOUT_NOTIFY,
                "Expenses",
                "ERP Reimbursement -> Approval & Payout Alert",
                "Routes high-value Reimbursements (> 15000) to Finance Manager approval and notifies Accounts & Billing for standard payouts.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"REIMBURSEMENT_REQUESTED\",\"eventType\":\"REIMBURSEMENT_REQUESTED\",\"filterExpression\":\"\"}",
                buildReimbursementApprovalAndPayoutNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_CREDIT_NOTE_APPROVAL_FLOW,
                "Account",
                "ERP Credit Note -> Finance Approval & Alert",
                "Routes high-value Credit Notes (> 50000) to Finance Manager approval and notifies Accounts & Billing for standard credit notes.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CREDIT_NOTE_CREATED\",\"eventType\":\"CREDIT_NOTE_CREATED\",\"filterExpression\":\"\"}",
                buildCreditNoteApprovalFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_DEBIT_NOTE_APPROVAL_FLOW,
                "Account",
                "ERP Debit Note -> Finance Approval & Alert",
                "Routes high-value Debit Notes (> 50000) to Finance Manager approval and notifies Accounts & Billing for standard debit notes.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"DEBIT_NOTE_CREATED\",\"eventType\":\"DEBIT_NOTE_CREATED\",\"filterExpression\":\"\"}",
                buildDebitNoteApprovalFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_JOURNAL_ENTRY_POSTED_ALERT,
                "Account",
                "ERP High-Value Journal Entry -> Finance Review Alert",
                "Alerts Finance Manager and Accounts & Billing whenever a posted GL Journal Entry exceeds 100000.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"JOURNAL_ENTRY_POSTED\",\"eventType\":\"JOURNAL_ENTRY_POSTED\",\"filterExpression\":\"\"}",
                buildJournalEntryPostedAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_MONTHLY_FINANCIAL_STATEMENT_DIGEST,
                "Account",
                "ERP Monthly Financial Statement Digest",
                "Scheduled monthly reminder for Finance & Owner to review Trial Balance, Profit & Loss, Balance Sheet, and Cash Flow.",
                AutomationTriggerType.SCHEDULE,
                "{\"cronExpression\":\"0 9 1 * *\",\"timezone\":\"Asia/Kolkata\"}",
                buildMonthlyFinancialStatementDigestGraph()
        );
        seedBuiltInTemplate(
                KEY_GST_GSTR1_GSTR3B_FILING_REMINDER,
                "GST",
                "GST GSTR-1 & GSTR-3B Monthly Filing Reminder",
                "Scheduled monthly pre-filing reminder enriched with live Output GST, Available ITC, and Net GST Payable to review and file GSTR-1 and GSTR-3B.",
                AutomationTriggerType.SCHEDULE,
                "{\"cronExpression\":\"0 9 10 * *\",\"timezone\":\"Asia/Kolkata\"}",
                buildGstGstr1Gstr3bFilingReminderGraph()
        );
        seedBuiltInTemplate(
                KEY_GST_GSTR2B_ITC_HSN_RECON_FLOW,
                "GST",
                "GST GSTR-2B, ITC & HSN Reconciliation Flow",
                "Scheduled monthly reconciliation reminder to match GSTR-2B vs ITC Report, verify HSN Summary, and prepare Export Returns.",
                AutomationTriggerType.SCHEDULE,
                "{\"cronExpression\":\"0 10 14 * *\",\"timezone\":\"Asia/Kolkata\"}",
                buildGstGstr2bItcHsnReconFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_GST_GSTR2B_DISCREPANCY_ALERT,
                "GST",
                "GST GSTR-2B Reconciliation Discrepancy Alert",
                "Alerts Finance Manager and Accountant when a GSTR-2B reconciliation completes with mismatched or missing purchase invoices.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"GSTR2B_RECONCILIATION_COMPLETED\",\"eventType\":\"GSTR2B_RECONCILIATION_COMPLETED\",\"filterExpression\":\"\"}",
                buildGstGstr2bDiscrepancyAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_OPENING_STOCK_POSTED_NOTIFY,
                "Inventory",
                "Inventory Opening Stock -> Posting & Ledger Alert",
                "Notifies Inventory Manager and Accounts & Billing when Opening Stock is recorded and posted to inventory.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"OPENING_STOCK_POSTED\",\"eventType\":\"OPENING_STOCK_POSTED\",\"filterExpression\":\"\"}",
                buildOpeningStockPostedNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_INVENTORY_STOCK_RESERVATION_FLOW,
                "Inventory",
                "Inventory Stock Reservation -> Hold & Shortfall Alert",
                "Evaluates stock reservations on sales-order holds and alerts Warehouse & Inventory Managers on shortfalls or confirms reservation.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"STOCK_RESERVATION_CREATED\",\"eventType\":\"STOCK_RESERVATION_CREATED\",\"filterExpression\":\"\"}",
                buildInventoryStockReservationFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_INVENTORY_STOCK_TRANSFER_APPROVAL,
                "Inventory",
                "Inventory Stock Transfer -> Warehouse Approval Flow",
                "Routes high-quantity or high-value inter-warehouse stock transfers for Warehouse Manager approval and notifies standard transfers.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"STOCK_TRANSFER_CREATED\",\"eventType\":\"STOCK_TRANSFER_CREATED\",\"filterExpression\":\"\"}",
                buildInventoryStockTransferApprovalGraph()
        );
        seedBuiltInTemplate(
                KEY_INVENTORY_STOCK_ADJUSTMENT_APPROVAL,
                "Inventory",
                "Inventory Stock Adjustment -> Damage/Loss & Value Approval",
                "Routes high-value or damage/loss stock adjustments to Inventory Manager approval and logs standard adjustments.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"STOCK_ADJUSTMENT_SUBMITTED\",\"eventType\":\"STOCK_ADJUSTMENT_SUBMITTED\",\"filterExpression\":\"\"}",
                buildInventoryStockAdjustmentApprovalGraph()
        );
        seedBuiltInTemplate(
                KEY_INVENTORY_POSTING_AUDIT_FLOW,
                "Inventory",
                "Inventory Posting -> Accounting & Audit Notification",
                "Triggered when stock movements or adjustments post to accounting, sending audit notifications to Accounts & Inventory.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"INVENTORY_POSTING_COMPLETED\",\"eventType\":\"INVENTORY_POSTING_COMPLETED\",\"filterExpression\":\"\"}",
                buildInventoryPostingAuditFlowGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_LEAD_CREATED_ASSIGN_ALERT,
                "CRM",
                "CRM Lead Created -> First-Touch SLA & Sales Manager Alert",
                "Notifies Sales Manager and assigned representative when a new Lead is created for timely first-touch SLA follow-up.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"LEAD_CREATED\",\"eventType\":\"LEAD_CREATED\",\"filterExpression\":\"\"}",
                buildCrmLeadCreatedAssignAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_OPPORTUNITY_WON_NOTIFY,
                "CRM",
                "CRM Opportunity Won -> Deal Celebration & Billing Handoff",
                "Alerts Sales Manager and Accounts & Billing on high-value (> 100000) won opportunities, or sends standard win confirmation.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"OPPORTUNITY_WON\",\"eventType\":\"OPPORTUNITY_WON\",\"filterExpression\":\"\"}",
                buildCrmOpportunityWonNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_TASK_FOLLOWUP_ALERT,
                "CRM",
                "CRM Task Created -> Assignee Follow-Up Alert",
                "Notifies assignee and Sales team when a new CRM Action Task is created.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_TASK_CREATED\",\"eventType\":\"CRM_TASK_CREATED\",\"filterExpression\":\"\"}",
                buildCrmTaskFollowupAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT,
                "CRM",
                "CRM Qualified Lead -> Auto-Create Account & Contact",
                "Automatically creates or links a CRM Account and Contact when a Lead is qualified (B2B vs Individual routing) and notifies the assigned sales representative.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"LEAD_QUALIFIED\",\"eventType\":\"LEAD_QUALIFIED\",\"filterExpression\":\"\"}",
                buildCrmQualifiedLeadToAccountAndContactGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_OPPORTUNITY_STAGE_FOLLOWUP,
                "CRM",
                "CRM Opportunity Stage Follow-Up Automation",
                "Automatically creates stage-specific follow-up tasks in Sales & CRM when an Opportunity is created or moves across pipeline stages.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"OPPORTUNITY_CREATED,OPPORTUNITY_STAGE_CHANGED\",\"eventType\":\"OPPORTUNITY_STAGE_CHANGED\",\"filterExpression\":\"\"}",
                buildCrmOpportunityStageFollowupGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_NEW_LEAD_INSTANT_FOLLOWUP,
                "CRM",
                "New Lead Instant Follow-Up Task",
                "Automatically schedules an immediate first-call task when a new Lead is created.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_LEAD_CREATED\",\"eventType\":\"CRM_LEAD_CREATED\",\"filterExpression\":\"\"}",
                buildCrmNewLeadInstantFollowupGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_HOT_LEAD_PRIORITY_ALERT,
                "CRM",
                "Hot Lead Priority Alert",
                "When a new Lead has score >= 70, schedules a priority discovery demo task and logs an automated Hot Lead activity.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_LEAD_CREATED\",\"eventType\":\"CRM_LEAD_CREATED\",\"filterExpression\":\"\"}",
                buildCrmHotLeadPriorityAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP,
                "CRM",
                "Opportunity Proposal Follow-Up",
                "Creates a high-priority follow-up task when an Opportunity enters Proposal or Negotiation.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_OPPORTUNITY_STAGE_CHANGED\",\"eventType\":\"CRM_OPPORTUNITY_STAGE_CHANGED\",\"filterExpression\":\"\"}",
                buildCrmOpportunityProposalFollowupGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_LEAD_CONVERTED_KICKOFF,
                "CRM",
                "Lead Converted Kickoff Activity",
                "Logs a conversion kickoff note and creates a qualification call task when a Lead is converted to an Opportunity.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_LEAD_CONVERTED\",\"eventType\":\"CRM_LEAD_CONVERTED\",\"filterExpression\":\"\"}",
                buildCrmLeadConvertedKickoffGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_INTEGRATION_SYNC_FAILURE_ALERT,
                "CRM",
                "CRM Integration Sync Failure Alert",
                "Alerts Sales Manager and Admin via Email & Bell/Chat notification whenever a webhook or marketplace integration sync fails.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_INTEGRATION_SYNC_FAILED\",\"eventType\":\"CRM_INTEGRATION_SYNC_FAILED\",\"filterExpression\":\"\"}",
                buildCrmIntegrationSyncFailureAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_CRM_INBOUND_CHANNEL_LEAD_INTAKE,
                "CRM",
                "CRM Inbound Channel Lead Intake & Welcome",
                "Logs an automated intake activity on the Lead whenever captured via Facebook Lead Ads, Instagram, IndiaMART, TradeIndia, or Webhooks.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"CRM_LEAD_CREATED\",\"eventType\":\"CRM_LEAD_CREATED\",\"filterExpression\":\"\"}",
                buildCrmInboundChannelLeadIntakeGraph()
        );
        seedBuiltInTemplate(
                KEY_MFG_PRODUCTION_ORDER_APPROVAL_AND_NOTIFY,
                "Manufacturing",
                "Production Order Created -> Approval & Shop-Floor Notification",
                "Evaluates newly created Production Orders, routes high-value (> 100000) or high-quantity (> 500) orders to Production Manager approval, and notifies production & inventory teams.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"PRODUCTION_ORDER_CREATED\",\"eventType\":\"PRODUCTION_ORDER_CREATED\",\"filterExpression\":\"\"}",
                buildMfgProductionOrderApprovalAndNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_MFG_BOM_APPROVED_NOTIFY,
                "Manufacturing",
                "Bill of Materials Approved -> Production & Inventory Notification",
                "Notifies Production Manager and Inventory Manager when a Bill of Materials (BOM) is approved for manufacturing.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"BOM_APPROVED\",\"eventType\":\"BOM_APPROVED\",\"filterExpression\":\"\"}",
                buildMfgBomApprovedNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_MFG_MATERIAL_CONSUMPTION_ALERT,
                "Manufacturing",
                "Material Consumption Posted -> Inventory & Accounts Alert",
                "Notifies Inventory Manager and Accounts & Billing when raw materials are consumed against a Production Order.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"MATERIAL_CONSUMPTION_POSTED\",\"eventType\":\"MATERIAL_CONSUMPTION_POSTED\",\"filterExpression\":\"\"}",
                buildMfgMaterialConsumptionAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_MFG_BATCH_QUALITY_HOLD_ALERT,
                "Manufacturing",
                "Batch Quality Hold -> QC & Production Escalation Alert",
                "Alerts Quality Manager and Production Manager when a manufacturing batch fails quality inspection.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"BATCH_QUALITY_FAILED\",\"eventType\":\"BATCH_QUALITY_FAILED\",\"filterExpression\":\"\"}",
                buildMfgBatchQualityHoldAlertGraph()
        );
        seedBuiltInTemplate(
                KEY_MFG_JOB_CARD_AND_WIP_COMPLETION_NOTIFY,
                "Manufacturing",
                "WIP & Job Card Completed -> Finished Goods Ready Notification",
                "Notifies Production Manager and Inventory Manager when WIP / Production completion posts finished goods output.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"WIP_COMPLETED\",\"eventType\":\"WIP_COMPLETED\",\"filterExpression\":\"\"}",
                buildMfgJobCardAndWipCompletionNotifyGraph()
        );
        seedBuiltInTemplate(
                KEY_HR_LEAVE_REQUESTED,
                "HR & Payroll",
                "Leave Request Submitted -> Manager Approval & Notification",
                "Evaluates newly submitted leave requests, routes extended leave (> 3 days) to HR Manager approval, and notifies reporting managers via email & Company Chat.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"HR_LEAVE_REQUESTED\",\"eventType\":\"HR_LEAVE_REQUESTED\",\"filterExpression\":\"\"}",
                buildHrLeaveRequestedGraph()
        );
        seedBuiltInTemplate(
                KEY_HR_LEAVE_DECISION_RECORDED,
                "HR & Payroll",
                "Leave Approved / Rejected -> Employee & Team Alert",
                "Notifies the employee and updates team visibility whenever a leave request decision (APPROVED or REJECTED) is recorded.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"HR_LEAVE_DECISION_RECORDED\",\"eventType\":\"HR_LEAVE_DECISION_RECORDED\",\"filterExpression\":\"\"}",
                buildHrLeaveDecisionRecordedGraph()
        );
        seedBuiltInTemplate(
                KEY_HR_ATTENDANCE_ANOMALY_DETECTED,
                "HR & Payroll",
                "Attendance Anomaly / Missing Punch -> HR & Manager Alert",
                "Detects late arrivals, early departures, or missing biometric punches during attendance rollup and alerts HR & reporting managers.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"HR_ATTENDANCE_ANOMALY_DETECTED\",\"eventType\":\"HR_ATTENDANCE_ANOMALY_DETECTED\",\"filterExpression\":\"\"}",
                buildHrAttendanceAnomalyDetectedGraph()
        );
        seedBuiltInTemplate(
                KEY_HR_PAYROLL_CALCULATED,
                "HR & Payroll",
                "Payroll Run Calculated -> Pre-Approval Review & Accounting Check",
                "Notifies Finance and HR approvers with calculated net pay and employee count metrics for pre-approval review.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"HR_PAYROLL_CALCULATED\",\"eventType\":\"HR_PAYROLL_CALCULATED\",\"filterExpression\":\"\"}",
                buildHrPayrollCalculatedGraph()
        );
        seedBuiltInTemplate(
                KEY_HR_PAYROLL_FINALIZED,
                "HR & Payroll",
                "Payroll Run Finalized -> Journal Posting & Payslip Dispatch",
                "Coordinates finalized payroll run journal posting to Account service and triggers payslip delivery / HR_PAYSLIPS_READY alerts.",
                AutomationTriggerType.ERP_EVENT,
                "{\"eventName\":\"HR_PAYROLL_FINALIZED\",\"eventType\":\"HR_PAYROLL_FINALIZED\",\"filterExpression\":\"\"}",
                buildHrPayrollFinalizedGraph()
        );
        builtInSeeded.set(true);
    }

    @Override
    @Transactional
    public List<AutomationWorkflowResponse> listSystemTemplates() {
        ensureBuiltInSeededOnce();
        List<AutomationWorkflow> list = workflowRepository.findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc();
        return list == null ? Collections.emptyList() : list.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationWorkflowResponse getSystemTemplate(UUID id) {
        return toResponse(findSystemTemplate(id));
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse createSystemTemplate(SystemAdminTemplateRequest request, UUID userId, String username) {
        if (request == null || !StringUtils.hasText(request.getName())) {
            throw new WorkflowValidationException("Template name is required");
        }
        String trimmedName = request.getName().trim();
        String key = normalizeTemplateKey(StringUtils.hasText(request.getTemplateKey()) ? request.getTemplateKey() : trimmedName);

        if (workflowRepository.existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse(key)) {
            throw new WorkflowValidationException("A system workflow template with key '" + key + "' already exists.");
        }

        String graph = StringUtils.hasText(request.getDraftGraph()) ? request.getDraftGraph() : "{\"nodes\":[],\"edges\":[]}";
        validateJson(graph, "draftGraph");
        if (StringUtils.hasText(request.getTriggerConfig())) {
            validateJson(request.getTriggerConfig(), "triggerConfig");
        }

        boolean active = request.getIsActive() == null || Boolean.TRUE.equals(request.getIsActive());
        AutomationTriggerType triggerType = request.getTriggerType() != null
                ? request.getTriggerType()
                : AutomationTriggerType.ERP_EVENT;

        AutomationTemplateFolder resolvedFolderEntity = resolveFolderForAssignment(request.getFolderId(), request.getFolderName());
        String resolvedFolder = resolvedFolderEntity != null
                ? resolvedFolderEntity.getName()
                : (StringUtils.hasText(request.getFolderName()) ? request.getFolderName().trim() : "General");
        UUID resolvedFolderId = resolvedFolderEntity != null ? resolvedFolderEntity.getId() : request.getFolderId();

        LocalDateTime now = LocalDateTime.now();
        AutomationWorkflow template = AutomationWorkflow.builder()
                .companyId(null)
                .name(trimmedName)
                .description(request.getDescription())
                .status(active ? AutomationWorkflowStatus.ACTIVE : AutomationWorkflowStatus.INACTIVE)
                .triggerType(triggerType)
                .triggerConfig(StringUtils.hasText(request.getTriggerConfig())
                        ? request.getTriggerConfig()
                        : "{\"eventName\":\"QUOTATION_CREATED\"}")
                .draftGraph(graph)
                .publishedVersion(1)
                .isSystemTemplate(true)
                .templateKey(key)
                .sourceTemplateId(null)
                .folderName(resolvedFolder)
                .folderId(resolvedFolderId)
                .version(0L)
                .build();
        template.setCreatedBy(userId);
        template.setCreatedByUsername(username);
        template.setUpdatedBy(userId);
        template.setUpdatedByUsername(username);
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        template.setIsDeleted(false);

        return toResponse(workflowRepository.save(template));
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse updateSystemTemplate(UUID id, SystemAdminTemplateRequest request, UUID userId, String username) {
        AutomationWorkflow template = findSystemTemplate(id);
        if (request == null) {
            return toResponse(template);
        }

        if (StringUtils.hasText(request.getName())) {
            template.setName(request.getName().trim());
        }
        if (StringUtils.hasText(request.getTemplateKey())) {
            String key = normalizeTemplateKey(request.getTemplateKey());
            if (workflowRepository.existsByTemplateKeyAndIsSystemTemplateTrueAndIdNotAndIsDeletedFalse(key, id)) {
                throw new WorkflowValidationException("Another system template already uses templateKey '" + key + "'.");
            }
            template.setTemplateKey(key);
        }
        if (request.getDescription() != null) {
            template.setDescription(request.getDescription());
        }
        if (request.getTriggerType() != null) {
            template.setTriggerType(request.getTriggerType());
        }
        if (request.getTriggerConfig() != null) {
            if (StringUtils.hasText(request.getTriggerConfig())) {
                validateJson(request.getTriggerConfig(), "triggerConfig");
            }
            template.setTriggerConfig(request.getTriggerConfig());
        }
        if (request.getDraftGraph() != null) {
            validateJson(request.getDraftGraph(), "draftGraph");
            template.setDraftGraph(request.getDraftGraph());
        }
        if (request.getIsActive() != null) {
            template.setStatus(Boolean.TRUE.equals(request.getIsActive())
                    ? AutomationWorkflowStatus.ACTIVE
                    : AutomationWorkflowStatus.INACTIVE);
        }
        if (request.getFolderId() != null || request.getFolderName() != null) {
            AutomationTemplateFolder resolvedFolderEntity = resolveFolderForAssignment(request.getFolderId(), request.getFolderName());
            if (resolvedFolderEntity != null) {
                template.setFolderId(resolvedFolderEntity.getId());
                template.setFolderName(resolvedFolderEntity.getName());
            } else if (request.getFolderName() != null) {
                template.setFolderId(null);
                template.setFolderName(StringUtils.hasText(request.getFolderName())
                        ? request.getFolderName().trim()
                        : "General");
            }
        }

        int currentPub = template.getPublishedVersion() != null ? template.getPublishedVersion() : 0;
        template.setPublishedVersion(currentPub + 1);
        template.setUpdatedBy(userId);
        template.setUpdatedByUsername(username);
        template.setUpdatedAt(LocalDateTime.now());

        return toResponse(workflowRepository.save(template));
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse toggleSystemTemplateActive(UUID id, UUID userId, String username) {
        AutomationWorkflow template = findSystemTemplate(id);
        AutomationWorkflowStatus next = template.getStatus() == AutomationWorkflowStatus.ACTIVE
                ? AutomationWorkflowStatus.INACTIVE
                : AutomationWorkflowStatus.ACTIVE;
        template.setStatus(next);
        template.setUpdatedBy(userId);
        template.setUpdatedByUsername(username);
        template.setUpdatedAt(LocalDateTime.now());
        return toResponse(workflowRepository.save(template));
    }

    @Override
    @Transactional
    public void deleteSystemTemplate(UUID id, UUID userId, String username) {
        AutomationWorkflow template = findSystemTemplate(id);
        template.setStatus(AutomationWorkflowStatus.ARCHIVED);
        template.setIsDeleted(true);
        template.setDeletedBy(userId);
        template.setDeletedByUsername(username);
        template.setDeletedAt(LocalDateTime.now());
        template.setUpdatedAt(LocalDateTime.now());
        workflowRepository.save(template);
    }

    @Override
    @Transactional
    public int provisionDefaultWorkflowsForCompany(UUID companyId) {
        if (companyId == null) {
            return 0;
        }
        ensureBuiltInSeededOnce();

        List<AutomationWorkflow> activeTemplates = workflowRepository
                .findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc(AutomationWorkflowStatus.ACTIVE);
        if (activeTemplates == null || activeTemplates.isEmpty()) {
            return 0;
        }

        int provisioned = 0;
        for (AutomationWorkflow template : activeTemplates) {
            if (cloneTemplateToCompanyIfMissing(template, companyId)) {
                provisioned++;
            }
        }
        if (provisioned > 0) {
            log.info("Provisioned {} default automation workflow(s) for companyId={}", provisioned, companyId);
        }
        return provisioned;
    }

    @Override
    @Transactional
    public SystemTemplateSyncResultResponse syncAllCompanies() {
        return syncAllCompanies(false);
    }

    @Override
    @Transactional
    public SystemTemplateSyncResultResponse syncAllCompanies(boolean overwriteExisting) {
        ensureBuiltInSeededOnce();
        List<AutomationWorkflow> activeTemplates = workflowRepository
                .findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc(AutomationWorkflowStatus.ACTIVE);

        Set<UUID> companyIds = discoverAllActiveCompanyIds();
        int templateCount = activeTemplates != null ? activeTemplates.size() : 0;
        int totalProvisioned = 0;
        int totalSkipped = 0;
        int failedCompanies = 0;
        List<String> details = new ArrayList<>();

        for (UUID compId : companyIds) {
            try {
                int createdForCompany = 0;
                if (activeTemplates != null) {
                    for (AutomationWorkflow template : activeTemplates) {
                        if (syncTemplateToCompany(template, compId, overwriteExisting)) {
                            createdForCompany++;
                            totalProvisioned++;
                        } else {
                            totalSkipped++;
                        }
                    }
                }
                details.add("company=" + compId + ": provisioned=" + createdForCompany);
            } catch (Exception ex) {
                failedCompanies++;
                details.add("company=" + compId + ": failed (" + ex.getMessage() + ")");
                log.warn("Failed syncing default workflows for company {}: {}", compId, ex.getMessage());
            }
        }

        return SystemTemplateSyncResultResponse.builder()
                .templatesEvaluated(templateCount)
                .companiesTargeted(companyIds.size())
                .workflowsProvisioned(totalProvisioned)
                .skippedExisting(totalSkipped)
                .failedCompanies(failedCompanies)
                .syncedAt(LocalDateTime.now())
                .details(details)
                .build();
    }

    private boolean cloneTemplateToCompanyIfMissing(AutomationWorkflow template, UUID companyId) {
        return syncTemplateToCompany(template, companyId, false);
    }

    private boolean syncTemplateToCompany(AutomationWorkflow template, UUID companyId, boolean overwriteExisting) {
        if (template == null || companyId == null) {
            return false;
        }
        String key = StringUtils.hasText(template.getTemplateKey())
                ? template.getTemplateKey().trim()
                : "TPL_" + template.getId();

        Optional<AutomationWorkflow> existingOpt = workflowRepository
                .findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(companyId, key);
        if ((existingOpt == null || existingOpt.isEmpty()) && template.getId() != null) {
            existingOpt = workflowRepository.findFirstByCompanyIdAndSourceTemplateIdAndIsDeletedFalse(companyId, template.getId());
        }

        if (existingOpt != null && existingOpt.isPresent()) {
            AutomationWorkflow existing = existingOpt.get();
            int templateVersion = template.getPublishedVersion() != null ? template.getPublishedVersion() : 1;
            int cloneVersion = existing.getPublishedVersion() != null ? existing.getPublishedVersion() : 1;
            boolean unmodifiedClone = "system-template-provisioner".equals(existing.getUpdatedByUsername());

            if (!overwriteExisting && !(templateVersion > cloneVersion && unmodifiedClone)) {
                String desiredFolder = StringUtils.hasText(template.getFolderName()) ? template.getFolderName().trim() : null;
                String currentFolder = StringUtils.hasText(existing.getFolderName()) ? existing.getFolderName().trim() : null;
                if (desiredFolder != null && !desiredFolder.equals(currentFolder)) {
                    existing.setFolderName(desiredFolder);
                    if (existing.getSourceTemplateId() == null && template.getId() != null) {
                        existing.setSourceTemplateId(template.getId());
                    }
                    existing.setUpdatedAt(LocalDateTime.now());
                    workflowRepository.save(existing);
                    return true;
                }
                return false;
            }

            LocalDateTime now = LocalDateTime.now();
            String graph = StringUtils.hasText(template.getDraftGraph()) ? template.getDraftGraph() : "{\"nodes\":[],\"edges\":[]}";
            int nextVersion = Math.max(templateVersion, cloneVersion + 1);
            if (templateVersion > cloneVersion && !overwriteExisting) {
                nextVersion = templateVersion;
            }

            existing.setDescription(template.getDescription());
            existing.setTriggerType(template.getTriggerType() != null ? template.getTriggerType() : AutomationTriggerType.ERP_EVENT);
            existing.setTriggerConfig(template.getTriggerConfig());
            existing.setDraftGraph(graph);
            existing.setPublishedVersion(nextVersion);
            existing.setSourceTemplateId(template.getId());
            existing.setTemplateKey(key);
            existing.setFolderName(template.getFolderName());
            existing.setUpdatedByUsername("system-template-provisioner");
            existing.setUpdatedAt(now);
            AutomationWorkflow savedUpdate = workflowRepository.save(existing);

            if (versionRepository != null) {
                AutomationWorkflowVersion updatedVersion = AutomationWorkflowVersion.builder()
                        .companyId(companyId)
                        .workflow(savedUpdate)
                        .versionNumber(nextVersion)
                        .publishedGraph(graph)
                        .triggerType(savedUpdate.getTriggerType())
                        .triggerConfig(savedUpdate.getTriggerConfig())
                        .changeSummary("Synced from System Default template: " + key + " v" + templateVersion)
                        .publishedByUsername("system-template-provisioner")
                        .publishedAt(now)
                        .build();
                versionRepository.save(updatedVersion);
            }
            return true;
        }

        if (workflowRepository.existsByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(companyId, key)) {
            return false;
        }
        if (template.getId() != null && workflowRepository.existsByCompanyIdAndSourceTemplateIdAndIsDeletedFalse(companyId, template.getId())) {
            return false;
        }

        String candidateName = resolveUniqueCloneName(companyId, template.getName(), key);
        LocalDateTime now = LocalDateTime.now();
        String graph = StringUtils.hasText(template.getDraftGraph()) ? template.getDraftGraph() : "{\"nodes\":[],\"edges\":[]}";
        int initialVer = template.getPublishedVersion() != null ? template.getPublishedVersion() : 1;

        AutomationWorkflow cloned = AutomationWorkflow.builder()
                .companyId(companyId)
                .name(candidateName)
                .description(template.getDescription())
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(template.getTriggerType() != null ? template.getTriggerType() : AutomationTriggerType.ERP_EVENT)
                .triggerConfig(template.getTriggerConfig())
                .draftGraph(graph)
                .publishedVersion(initialVer)
                .isSystemTemplate(false)
                .templateKey(key)
                .sourceTemplateId(template.getId())
                .folderName(template.getFolderName())
                .version(0L)
                .build();
        cloned.setCreatedByUsername("system-template-provisioner");
        cloned.setUpdatedByUsername("system-template-provisioner");
        cloned.setCreatedAt(now);
        cloned.setUpdatedAt(now);
        cloned.setIsDeleted(false);

        AutomationWorkflow savedClone = workflowRepository.save(cloned);

        if (versionRepository != null) {
            AutomationWorkflowVersion initialVersion = AutomationWorkflowVersion.builder()
                    .companyId(companyId)
                    .workflow(savedClone)
                    .versionNumber(initialVer)
                    .publishedGraph(graph)
                    .triggerType(savedClone.getTriggerType())
                    .triggerConfig(savedClone.getTriggerConfig())
                    .changeSummary("Auto-provisioned from System Default template: " + key)
                    .publishedByUsername("system-template-provisioner")
                    .publishedAt(now)
                    .build();
            versionRepository.save(initialVersion);
        }

        return true;
    }

    private String resolveUniqueCloneName(UUID companyId, String baseName, String key) {
        String cleanBase = StringUtils.hasText(baseName) ? baseName.trim() : "System Workflow " + key;
        if (!workflowRepository.existsByCompanyIdAndNameAndIsDeletedFalse(companyId, cleanBase)) {
            return cleanBase;
        }
        String withSuffix = cleanBase + " (System Default)";
        if (!workflowRepository.existsByCompanyIdAndNameAndIsDeletedFalse(companyId, withSuffix)) {
            return withSuffix;
        }
        return cleanBase + " (" + key + ")";
    }

    private Set<UUID> discoverAllActiveCompanyIds() {
        Set<UUID> companyIds = new LinkedHashSet<>();

        if (ssoService != null) {
            try {
                List<UUID> orgIds = ssoService.getActiveOrganizationIds();
                if (orgIds != null) {
                    for (UUID orgId : orgIds) {
                        if (orgId == null) continue;
                        try {
                            List<CompanyRoleMappingDto> companies = ssoService.getCompanyRoleMappings(orgId);
                            if (companies != null) {
                                companies.stream()
                                        .map(CompanyRoleMappingDto::getCompanyId)
                                        .filter(Objects::nonNull)
                                        .forEach(companyIds::add);
                            }
                        } catch (Exception orgEx) {
                            log.warn("Failed fetching companies for organization {}: {}", orgId, orgEx.getMessage());
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not discover companies via SSO service: {}", ex.getMessage());
            }
        }

        try {
            List<UUID> known = workflowRepository.findDistinctCompanyIds();
            if (known != null) {
                known.stream().filter(Objects::nonNull).forEach(companyIds::add);
            }
        } catch (Exception ignored) {
        }

        if (workflowDefinitionRepository != null) {
            try {
                List<WorkflowDefinition> defs = workflowDefinitionRepository.findAll();
                if (defs != null) {
                    defs.stream()
                            .map(WorkflowDefinition::getCompanyId)
                            .filter(Objects::nonNull)
                            .forEach(companyIds::add);
                }
            } catch (Exception ignored) {
            }
        }

        return companyIds;
    }

    // ─── SystemAdmin Template Folder Management & Hierarchy ──────────────────

    @Override
    @Transactional
    public List<SystemAdminTemplateFolderResponse> listTemplateFolders() {
        ensureBuiltInSeededOnce();
        ensureDefaultFoldersSeeded();
        return buildFolderResponses(false);
    }

    @Override
    @Transactional
    public List<SystemAdminTemplateFolderResponse> getTemplateFolderTree() {
        ensureBuiltInSeededOnce();
        ensureDefaultFoldersSeeded();
        return buildFolderResponses(true);
    }

    @Override
    @Transactional
    public SystemAdminTemplateFolderResponse createTemplateFolder(
            SystemAdminTemplateFolderRequest request, UUID userId, String username) {
        if (templateFolderRepository == null) {
            throw new WorkflowValidationException("Template folder repository is not configured.");
        }
        ensureDefaultFoldersSeeded();
        String trimmedName = validateFolderName(request != null ? request.getName() : null);
        UUID parentId = request.getParentFolderId();
        if (parentId != null) {
            templateFolderRepository.findByIdAndIsDeletedFalse(parentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent folder not found: " + parentId));
        }
        if (templateFolderRepository.existsByParentFolderIdAndNameIgnoreCaseAndIsDeletedFalse(parentId, trimmedName)) {
            throw new WorkflowValidationException("A folder named '" + trimmedName + "' already exists at this level.");
        }

        LocalDateTime now = LocalDateTime.now();
        AutomationTemplateFolder folder = AutomationTemplateFolder.builder()
                .name(trimmedName)
                .parentFolderId(parentId)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 100)
                .isSystemFolder(false)
                .build();
        folder.setCreatedBy(userId);
        folder.setCreatedByUsername(username);
        folder.setUpdatedBy(userId);
        folder.setUpdatedByUsername(username);
        folder.setCreatedAt(now);
        folder.setUpdatedAt(now);
        folder.setIsDeleted(false);

        AutomationTemplateFolder saved = templateFolderRepository.save(folder);
        return buildFolderResponses(false).stream()
                .filter(f -> saved.getId().equals(f.getId()))
                .findFirst()
                .orElseGet(() -> SystemAdminTemplateFolderResponse.builder()
                        .id(saved.getId())
                        .name(saved.getName())
                        .parentFolderId(saved.getParentFolderId())
                        .fullPath(saved.getName())
                        .displayOrder(saved.getDisplayOrder())
                        .isSystemFolder(saved.isSystemFolder())
                        .createdAt(saved.getCreatedAt())
                        .updatedAt(saved.getUpdatedAt())
                        .build());
    }

    @Override
    @Transactional
    public SystemAdminTemplateFolderResponse updateTemplateFolder(
            UUID folderId, SystemAdminTemplateFolderRequest request, UUID userId, String username) {
        if (templateFolderRepository == null) {
            throw new WorkflowValidationException("Template folder repository is not configured.");
        }
        AutomationTemplateFolder folder = templateFolderRepository.findByIdAndIsDeletedFalse(folderId)
                .orElseThrow(() -> new ResourceNotFoundException("Template folder not found: " + folderId));

        String oldName = folder.getName();
        String newName = (request != null && request.getName() != null)
                ? validateFolderName(request.getName())
                : oldName;

        final UUID targetParentId = request != null
                ? request.getParentFolderId()
                : folder.getParentFolderId();

        if (targetParentId != null) {
            if (targetParentId.equals(folderId)) {
                throw new WorkflowValidationException("A folder cannot be its own parent.");
            }
            templateFolderRepository.findByIdAndIsDeletedFalse(targetParentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent folder not found: " + targetParentId));
            validateNoFolderCycle(folderId, targetParentId);
        }

        if (templateFolderRepository.existsByParentFolderIdAndNameIgnoreCaseAndIdNotAndIsDeletedFalse(
                targetParentId, newName, folderId)) {
            throw new WorkflowValidationException("A folder named '" + newName + "' already exists at this level.");
        }

        folder.setName(newName);
        folder.setParentFolderId(targetParentId);
        if (request != null && request.getDisplayOrder() != null) {
            folder.setDisplayOrder(request.getDisplayOrder());
        }
        folder.setUpdatedBy(userId);
        folder.setUpdatedByUsername(username);
        folder.setUpdatedAt(LocalDateTime.now());
        AutomationTemplateFolder saved = templateFolderRepository.save(folder);

        if (!newName.equals(oldName)) {
            propagateFolderRenameToTemplates(saved, oldName, newName, userId, username);
        }

        return buildFolderResponses(false).stream()
                .filter(f -> saved.getId().equals(f.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Template folder not found: " + folderId));
    }

    @Override
    @Transactional
    public void deleteTemplateFolder(UUID folderId, UUID reassignFolderId, UUID userId, String username) {
        if (templateFolderRepository == null) {
            throw new WorkflowValidationException("Template folder repository is not configured.");
        }
        AutomationTemplateFolder folder = templateFolderRepository.findByIdAndIsDeletedFalse(folderId)
                .orElseThrow(() -> new ResourceNotFoundException("Template folder not found: " + folderId));

        if (folder.isSystemFolder()) {
            throw new WorkflowValidationException("Built-in system folder '" + folder.getName() + "' cannot be deleted.");
        }

        AutomationTemplateFolder fallbackFolder = resolveDeleteFallbackFolder(folder, reassignFolderId);
        String fallbackName = fallbackFolder != null ? fallbackFolder.getName() : "General";
        UUID fallbackId = fallbackFolder != null ? fallbackFolder.getId() : null;

        LocalDateTime now = LocalDateTime.now();

        // Re-parent direct child folders to the deleted folder's parent (or reassignFolderId if valid)
        UUID childTargetParentId = (reassignFolderId != null && !reassignFolderId.equals(folderId))
                ? reassignFolderId
                : folder.getParentFolderId();
        List<AutomationTemplateFolder> children = templateFolderRepository
                .findByParentFolderIdAndIsDeletedFalseOrderByDisplayOrderAscNameAsc(folderId);
        for (AutomationTemplateFolder child : children) {
            child.setParentFolderId(childTargetParentId);
            child.setUpdatedBy(userId);
            child.setUpdatedByUsername(username);
            child.setUpdatedAt(now);
            templateFolderRepository.save(child);
        }

        // Reassign templates in this folder to fallback folder
        Set<UUID> touchedIds = new HashSet<>();
        List<AutomationWorkflow> byId = workflowRepository.findByIsSystemTemplateTrueAndFolderIdAndIsDeletedFalse(folderId);
        if (byId != null) {
            for (AutomationWorkflow wf : byId) {
                wf.setFolderId(fallbackId);
                wf.setFolderName(fallbackName);
                wf.setUpdatedBy(userId);
                wf.setUpdatedByUsername(username);
                wf.setUpdatedAt(now);
                workflowRepository.save(wf);
                touchedIds.add(wf.getId());
            }
        }
        List<AutomationWorkflow> byName = workflowRepository.findByIsSystemTemplateTrueAndFolderNameIgnoreCaseAndIsDeletedFalse(folder.getName());
        if (byName != null) {
            for (AutomationWorkflow wf : byName) {
                if (!touchedIds.contains(wf.getId()) && wf.getFolderId() == null) {
                    wf.setFolderId(fallbackId);
                    wf.setFolderName(fallbackName);
                    wf.setUpdatedBy(userId);
                    wf.setUpdatedByUsername(username);
                    wf.setUpdatedAt(now);
                    workflowRepository.save(wf);
                }
            }
        }

        folder.setIsDeleted(true);
        folder.setDeletedBy(userId);
        folder.setDeletedByUsername(username);
        folder.setDeletedAt(now);
        folder.setUpdatedBy(userId);
        folder.setUpdatedByUsername(username);
        folder.setUpdatedAt(now);
        templateFolderRepository.save(folder);
    }

    private void ensureDefaultFoldersSeeded() {
        if (templateFolderRepository == null) {
            return;
        }
        List<String> defaults = List.of("Sales", "Purchase", "Expenses", "Account", "GST", "Inventory", "Manufacturing", "CRM", "HR & Payroll", "General");
        for (int i = 0; i < defaults.size(); i++) {
            String name = defaults.get(i);
            if (templateFolderRepository.findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse(name).isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                AutomationTemplateFolder folder = AutomationTemplateFolder.builder()
                        .name(name)
                        .parentFolderId(null)
                        .displayOrder((i + 1) * 10)
                        .isSystemFolder(true)
                        .build();
                folder.setCreatedByUsername("system-seed");
                folder.setUpdatedByUsername("system-seed");
                folder.setCreatedAt(now);
                folder.setUpdatedAt(now);
                folder.setIsDeleted(false);
                templateFolderRepository.save(folder);
            }
        }
    }

    private AutomationTemplateFolder resolveFolderForAssignment(UUID folderId, String folderName) {
        if (templateFolderRepository == null) {
            return null;
        }
        ensureDefaultFoldersSeeded();
        if (folderId != null) {
            return templateFolderRepository.findByIdAndIsDeletedFalse(folderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Template folder not found: " + folderId));
        }
        if (StringUtils.hasText(folderName)) {
            String trimmed = folderName.trim();
            Optional<AutomationTemplateFolder> rootMatch = templateFolderRepository
                    .findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse(trimmed);
            if (rootMatch.isPresent()) {
                return rootMatch.get();
            }
            return templateFolderRepository.findByIsDeletedFalseOrderByDisplayOrderAscNameAsc().stream()
                    .filter(f -> f.getName() != null && f.getName().equalsIgnoreCase(trimmed))
                    .findFirst()
                    .orElse(null);
        }
        return templateFolderRepository.findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse("General")
                .orElse(null);
    }

    private AutomationTemplateFolder resolveDeleteFallbackFolder(AutomationTemplateFolder deleting, UUID reassignFolderId) {
        if (reassignFolderId != null) {
            if (reassignFolderId.equals(deleting.getId())) {
                throw new WorkflowValidationException("Cannot reassign templates to the folder being deleted.");
            }
            return templateFolderRepository.findByIdAndIsDeletedFalse(reassignFolderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Reassignment target folder not found: " + reassignFolderId));
        }
        if (deleting.getParentFolderId() != null) {
            Optional<AutomationTemplateFolder> parent = templateFolderRepository.findByIdAndIsDeletedFalse(deleting.getParentFolderId());
            if (parent.isPresent()) {
                return parent.get();
            }
        }
        return templateFolderRepository.findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse("General")
                .orElse(null);
    }

    private void validateNoFolderCycle(UUID folderId, UUID candidateParentId) {
        List<AutomationTemplateFolder> all = templateFolderRepository.findByIsDeletedFalseOrderByDisplayOrderAscNameAsc();
        Map<UUID, UUID> parentMap = new HashMap<>();
        for (AutomationTemplateFolder f : all) {
            parentMap.put(f.getId(), f.getParentFolderId());
        }
        UUID cursor = candidateParentId;
        Set<UUID> visited = new HashSet<>();
        while (cursor != null) {
            if (cursor.equals(folderId)) {
                throw new WorkflowValidationException("Invalid folder hierarchy: moving this folder under a descendant would create a cycle.");
            }
            if (!visited.add(cursor)) {
                break;
            }
            cursor = parentMap.get(cursor);
        }
    }

    private void propagateFolderRenameToTemplates(
            AutomationTemplateFolder folder, String oldName, String newName, UUID userId, String username) {
        LocalDateTime now = LocalDateTime.now();
        Set<UUID> updatedTemplateIds = new HashSet<>();

        List<AutomationWorkflow> byId = workflowRepository.findByIsSystemTemplateTrueAndFolderIdAndIsDeletedFalse(folder.getId());
        if (byId != null) {
            for (AutomationWorkflow wf : byId) {
                wf.setFolderName(newName);
                wf.setUpdatedBy(userId);
                wf.setUpdatedByUsername(username);
                wf.setUpdatedAt(now);
                workflowRepository.save(wf);
                updatedTemplateIds.add(wf.getId());
            }
        }

        List<AutomationWorkflow> byOldName = workflowRepository.findByIsSystemTemplateTrueAndFolderNameIgnoreCaseAndIsDeletedFalse(oldName);
        if (byOldName != null) {
            for (AutomationWorkflow wf : byOldName) {
                if (!updatedTemplateIds.contains(wf.getId()) && wf.getFolderId() == null) {
                    wf.setFolderId(folder.getId());
                    wf.setFolderName(newName);
                    wf.setUpdatedBy(userId);
                    wf.setUpdatedByUsername(username);
                    wf.setUpdatedAt(now);
                    workflowRepository.save(wf);
                    updatedTemplateIds.add(wf.getId());
                }
            }
        }
    }

    private String validateFolderName(String name) {
        if (!StringUtils.hasText(name)) {
            throw new WorkflowValidationException("Folder name is required.");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 100) {
            throw new WorkflowValidationException("Folder name must not exceed 100 characters.");
        }
        return trimmed;
    }

    private List<SystemAdminTemplateFolderResponse> buildFolderResponses(boolean asTree) {
        List<AutomationTemplateFolder> folders = templateFolderRepository != null
                ? templateFolderRepository.findByIsDeletedFalseOrderByDisplayOrderAscNameAsc()
                : List.of();
        List<AutomationWorkflow> templates = workflowRepository.findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc();

        Map<UUID, AutomationTemplateFolder> folderById = new LinkedHashMap<>();
        for (AutomationTemplateFolder f : folders) {
            folderById.put(f.getId(), f);
        }

        Map<UUID, Integer> templateCountByFolderId = new HashMap<>();
        Map<String, Integer> unlinkedCountByName = new HashMap<>();
        for (AutomationWorkflow wf : templates) {
            if (wf.getFolderId() != null && folderById.containsKey(wf.getFolderId())) {
                templateCountByFolderId.merge(wf.getFolderId(), 1, Integer::sum);
            } else {
                String name = StringUtils.hasText(wf.getFolderName()) ? wf.getFolderName().trim() : "General";
                unlinkedCountByName.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }

        Map<UUID, Integer> childCountByParent = new HashMap<>();
        for (AutomationTemplateFolder f : folders) {
            if (f.getParentFolderId() != null) {
                childCountByParent.merge(f.getParentFolderId(), 1, Integer::sum);
            }
        }

        Map<UUID, SystemAdminTemplateFolderResponse> dtoById = new LinkedHashMap<>();
        for (AutomationTemplateFolder f : folders) {
            AutomationTemplateFolder parent = f.getParentFolderId() != null ? folderById.get(f.getParentFolderId()) : null;
            int count = templateCountByFolderId.getOrDefault(f.getId(), 0);
            if (f.getParentFolderId() == null) {
                count += unlinkedCountByName.getOrDefault(f.getName().toLowerCase(Locale.ROOT), 0);
            }
            SystemAdminTemplateFolderResponse dto = SystemAdminTemplateFolderResponse.builder()
                    .id(f.getId())
                    .name(f.getName())
                    .parentFolderId(f.getParentFolderId())
                    .parentFolderName(parent != null ? parent.getName() : null)
                    .fullPath(computeFullPath(f, folderById))
                    .displayOrder(f.getDisplayOrder())
                    .isSystemFolder(f.isSystemFolder())
                    .templateCount(count)
                    .childFolderCount(childCountByParent.getOrDefault(f.getId(), 0))
                    .children(new ArrayList<>())
                    .createdAt(f.getCreatedAt())
                    .updatedAt(f.getUpdatedAt())
                    .build();
            dtoById.put(f.getId(), dto);
        }

        if (!asTree) {
            return new ArrayList<>(dtoById.values());
        }

        List<SystemAdminTemplateFolderResponse> roots = new ArrayList<>();
        for (SystemAdminTemplateFolderResponse dto : dtoById.values()) {
            if (dto.getParentFolderId() != null && dtoById.containsKey(dto.getParentFolderId())) {
                dtoById.get(dto.getParentFolderId()).getChildren().add(dto);
            } else {
                roots.add(dto);
            }
        }
        return roots;
    }

    private String computeFullPath(AutomationTemplateFolder folder, Map<UUID, AutomationTemplateFolder> folderById) {
        LinkedList<String> parts = new LinkedList<>();
        Set<UUID> visited = new HashSet<>();
        AutomationTemplateFolder cursor = folder;
        while (cursor != null && visited.add(cursor.getId())) {
            parts.addFirst(cursor.getName());
            cursor = cursor.getParentFolderId() != null ? folderById.get(cursor.getParentFolderId()) : null;
        }
        return String.join(" / ", parts);
    }

    private void ensureBuiltInSeededOnce() {
        if (builtInSeeded.get()) {
            return;
        }
        seedBuiltInTemplatesIfMissing();
    }

    private void seedBuiltInTemplate(String key,
                                     String name,
                                     String description,
                                     AutomationTriggerType triggerType,
                                     String triggerConfig,
                                     String draftGraph) {
        seedBuiltInTemplate(key, "Sales", name, description, triggerType, triggerConfig, draftGraph);
    }

    private void seedBuiltInTemplate(String key,
                                     String folderName,
                                     String name,
                                     String description,
                                     AutomationTriggerType triggerType,
                                     String triggerConfig,
                                     String draftGraph) {
        if (workflowRepository.existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse(key)) {
            return;
        }
        UUID resolvedFolderId = null;
        if (templateFolderRepository != null && StringUtils.hasText(folderName)) {
            resolvedFolderId = templateFolderRepository
                    .findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse(folderName.trim())
                    .map(AutomationTemplateFolder::getId)
                    .orElse(null);
        }
        LocalDateTime now = LocalDateTime.now();
        AutomationWorkflow template = AutomationWorkflow.builder()
                .companyId(null)
                .name(name)
                .description(description)
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(triggerType)
                .triggerConfig(triggerConfig)
                .draftGraph(draftGraph)
                .publishedVersion(1)
                .isSystemTemplate(true)
                .templateKey(key)
                .sourceTemplateId(null)
                .folderName(folderName)
                .folderId(resolvedFolderId)
                .version(0L)
                .build();
        template.setCreatedByUsername("system-seed");
        template.setUpdatedByUsername("system-seed");
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        template.setIsDeleted(false);
        workflowRepository.save(template);
        log.info("Seeded built-in SystemAdmin default workflow template: key={}, name={}", key, name);
    }

    private AutomationWorkflow findSystemTemplate(UUID id) {
        return workflowRepository.findByIdAndIsSystemTemplateTrueAndIsDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("SystemAdmin Automation Template", "id", id));
    }

    private String normalizeTemplateKey(String raw) {
        String cleaned = raw.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (!StringUtils.hasText(cleaned)) {
            throw new WorkflowValidationException("templateKey must contain alphanumeric characters");
        }
        return cleaned.length() > 128 ? cleaned.substring(0, 128) : cleaned;
    }

    private void validateJson(String json, String field) {
        try {
            objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new WorkflowValidationException("Invalid JSON in " + field + ": " + ex.getMessage());
        }
    }

    private AutomationWorkflowResponse toResponse(AutomationWorkflow w) {
        return AutomationWorkflowResponse.builder()
                .id(w.getId())
                .companyId(w.getCompanyId())
                .name(w.getName())
                .description(w.getDescription())
                .status(w.getStatus())
                .triggerType(w.getTriggerType())
                .triggerConfig(w.getTriggerConfig())
                .draftGraph(w.getDraftGraph())
                .publishedVersion(w.getPublishedVersion())
                .version(w.getVersion())
                .isSystemTemplate(w.isSystemTemplate())
                .templateKey(w.getTemplateKey())
                .sourceTemplateId(w.getSourceTemplateId())
                .folderName(w.getFolderName())
                .folderId(w.getFolderId())
                .systemDefault(!w.isSystemTemplate() && w.getSourceTemplateId() != null)
                .createdAt(w.getCreatedAt())
                .updatedAt(w.getUpdatedAt())
                .createdBy(w.getCreatedBy())
                .createdByUsername(w.getCreatedByUsername())
                .updatedBy(w.getUpdatedBy())
                .updatedByUsername(w.getUpdatedByUsername())
                .build();
    }

    private String buildQuotationApprovalAndPiFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_quote_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "QUOTATION_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_quote_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "quotationId": "{{ $trigger.documentId }}",
                          "quotationNumber": "{{ $trigger.documentNumber }}",
                          "amount": "{{ $trigger.amount }}",
                          "discountPct": "{{ $trigger.discountPct }}",
                          "createdByName": "{{ $trigger.createdByName }}",
                          "customerName": "{{ $trigger.customerName }}"
                        }
                      }
                    },
                    {
                      "id": "if_quote_threshold",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 360 },
                      "configuration": {
                        "expression": "$trigger.amount > 50000 || $trigger.discountPct > 10"
                      }
                    },
                    {
                      "id": "submit_quote_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 540 },
                      "configuration": {
                        "moduleName": "SALES",
                        "documentType": "QUOTATION",
                        "approverRole": "SALES_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "Auto-submitted for Sales Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_quote_auto",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 540 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Quotation {{ $trigger.documentNumber }} Created",
                        "content": "Quotation {{ $trigger.documentNumber }} created by {{ $trigger.createdByName }} (Amount: {{ $trigger.amount }}) passed standard rule check."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_quote_created", "target": "set_quote_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_quote_vars", "target": "if_quote_threshold", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "if_quote_threshold", "target": "submit_quote_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e4", "source": "if_quote_threshold", "target": "notify_quote_auto", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildQuotationApprovedAutoPiGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_quote_approved",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "QUOTATION_APPROVED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_approved_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "quotationId": "{{ $trigger.documentId }}",
                          "quotationNumber": "{{ $trigger.documentNumber }}",
                          "amount": "{{ $trigger.amount }}",
                          "customerId": "{{ $trigger.customerId }}",
                          "createdByName": "{{ $trigger.createdByName }}"
                        }
                      }
                    },
                    {
                      "id": "notify_pi_transfer_ready",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Quotation {{ $trigger.documentNumber }} Approved for PI Transfer",
                        "content": "Quotation {{ $trigger.documentNumber }} (created by {{ $trigger.createdByName }}) is approved and ready for Proforma Invoice (PI) transfer."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_quote_approved", "target": "set_approved_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_approved_vars", "target": "notify_pi_transfer_ready", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildQuotationRejectedReviseNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_quote_rejected",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "QUOTATION_REJECTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_rejected_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "quotationId": "{{ $trigger.documentId }}",
                          "quotationNumber": "{{ $trigger.documentNumber }}",
                          "createdByName": "{{ $trigger.createdByName }}",
                          "rejectionReason": "{{ $trigger.rejectionReason }}"
                        }
                      }
                    },
                    {
                      "id": "notify_quote_rejected",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "{{ $trigger.createdByEmail }}",
                        "subject": "Action Required: Quotation {{ $trigger.documentNumber }} Rejected",
                        "content": "Quotation {{ $trigger.documentNumber }} (created by {{ $trigger.createdByName }}) was rejected. Reason: {{ $trigger.rejectionReason }}. Please review and revise."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_quote_rejected", "target": "set_rejected_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_rejected_vars", "target": "notify_quote_rejected", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildSalesOrderApprovedAutoInvoiceGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_so_approved",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "SALES_ORDER_APPROVED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_so_invoice_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "orderId": "{{ $trigger.documentId }}",
                          "orderNumber": "{{ $trigger.documentNumber }}",
                          "customerId": "{{ $trigger.customerId }}",
                          "amount": "{{ $trigger.amount }}",
                          "quotationNumber": "{{ $trigger.quotationNumber }}"
                        }
                      }
                    },
                    {
                      "id": "create_draft_invoice",
                      "type": "erp:account:invoice:create",
                      "version": 1,
                      "label": "Account: Create Sales Invoice",
                      "position": { "x": 360, "y": 360 },
                      "configuration": {
                        "customerId": "{{ $trigger.customerId }}",
                        "invoiceNumber": "INV-AUTO-{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "currency": "INR",
                        "dueDateDays": 30,
                        "sourceSalesOrderId": "{{ $trigger.documentId }}",
                        "sourceSalesOrderNumber": "{{ $trigger.documentNumber }}",
                        "notes": "Auto-generated from approved Sales Order {{ $trigger.documentNumber }} (Quotation: {{ $trigger.quotationNumber }})"
                      }
                    },
                    {
                      "id": "notify_invoice_generated",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 540 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Draft Invoice Generated for Sales Order {{ $trigger.documentNumber }}",
                        "content": "Sales Order {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) has been approved and a draft Sales Invoice has been created for Accounts & Billing review."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_so_approved", "target": "set_so_invoice_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_so_invoice_vars", "target": "create_draft_invoice", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "create_draft_invoice", "target": "notify_invoice_generated", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildSalesOrderApprovalAndStockCheckGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_so_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "SALES_ORDER_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "check_so_stock",
                      "type": "erp:inventory:stock:check",
                      "version": 1,
                      "label": "Inventory: Check Stock",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "productSku": "{{ $trigger.primarySku }}",
                        "warehouseId": "{{ $trigger.warehouseId }}"
                      }
                    },
                    {
                      "id": "if_so_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 360 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000"
                      }
                    },
                    {
                      "id": "submit_so_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 540 },
                      "configuration": {
                        "moduleName": "SALES",
                        "documentType": "SALES_ORDER",
                        "approverRole": "SALES_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Sales Order (> 100000) submitted for Sales Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_so_confirmed",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 540 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Sales Order {{ $trigger.documentNumber }} Confirmed",
                        "content": "Sales Order {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) passed stock & standard value checks and is ready for dispatch."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_so_created", "target": "check_so_stock", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "check_so_stock", "target": "if_so_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "if_so_high_value", "target": "submit_so_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e4", "source": "if_so_high_value", "target": "notify_so_confirmed", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildProformaInvoiceApprovalAndSoHandoffGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_pi_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "PROFORMA_INVOICE_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_pi_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000"
                      }
                    },
                    {
                      "id": "submit_pi_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 400 },
                      "configuration": {
                        "moduleName": "ACCOUNT",
                        "documentType": "PROFORMA_INVOICE",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Proforma Invoice (> 100000) submitted for Finance Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_pi_so_ready",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 400 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Proforma Invoice {{ $trigger.documentNumber }} Ready for SO Conversion",
                        "content": "Proforma Invoice {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) is ready for customer payment and Sales Order conversion."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_pi_created", "target": "if_pi_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_pi_high_value", "target": "submit_pi_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_pi_high_value", "target": "notify_pi_so_ready", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildDeliveryChallanDispatchNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_dc_confirmed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "DELIVERY_CHALLAN_CONFIRMED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_dc_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "challanId": "{{ $trigger.documentId }}",
                          "dcNumber": "{{ $trigger.documentNumber }}",
                          "sourceSalesOrderNumber": "{{ $trigger.sourceSalesOrderNumber }}",
                          "customerName": "{{ $trigger.customerName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_dc_dispatched",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Dispatch Confirmed: Delivery Challan {{ $trigger.documentNumber }}",
                        "content": "Delivery Challan {{ $trigger.documentNumber }} for {{ $trigger.customerName }} (SO: {{ $trigger.sourceSalesOrderNumber }}) has been confirmed and dispatched. Accounts & Billing can proceed with final invoice posting."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_dc_confirmed", "target": "set_dc_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_dc_vars", "target": "notify_dc_dispatched", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildSalesInvoicePostedCustomerSendGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_invoice_posted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "SALES_INVOICE_POSTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_invoice_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "invoiceId": "{{ $trigger.documentId }}",
                          "invoiceNumber": "{{ $trigger.documentNumber }}",
                          "dueDate": "{{ $trigger.dueDate }}",
                          "customerName": "{{ $trigger.customerName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_invoice_posted",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Tax Invoice {{ $trigger.documentNumber }} Posted",
                        "content": "Sales Invoice {{ $trigger.documentNumber }} for {{ $trigger.customerName }} (Amount: {{ $trigger.amount }}, Due Date: {{ $trigger.dueDate }}) has been posted to the general ledger."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_invoice_posted", "target": "set_invoice_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_invoice_vars", "target": "notify_invoice_posted", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildReceiptVoucherPaymentAckGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_payment_received",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "PAYMENT_RECEIVED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_payment_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "receiptId": "{{ $trigger.documentId }}",
                          "receiptNo": "{{ $trigger.documentNumber }}",
                          "paymentMode": "{{ $trigger.paymentMode }}",
                          "referenceNo": "{{ $trigger.referenceNo }}",
                          "customerName": "{{ $trigger.customerName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_payment_ack",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.customerEmail }}",
                        "subject": "Payment Received: Receipt {{ $trigger.documentNumber }}",
                        "content": "Thank you {{ $trigger.customerName }}. Payment of {{ $trigger.amount }} via {{ $trigger.paymentMode }} (Ref: {{ $trigger.referenceNo }}) has been recorded under Receipt {{ $trigger.documentNumber }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_payment_received", "target": "set_payment_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_payment_vars", "target": "notify_payment_ack", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildPurchaseRequisitionApprovalGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_pr_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "PURCHASE_REQUISITION_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_pr_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.amount > 50000"
                      }
                    },
                    {
                      "id": "submit_pr_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 400 },
                      "configuration": {
                        "moduleName": "PURCHASE",
                        "documentType": "PURCHASE_REQUISITION",
                        "approverRole": "PURCHASE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Purchase Requisition (> 50000) submitted for Purchase Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_pr_auto",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 400 },
                      "configuration": {
                        "channelName": "Purchase & Procurement",
                        "recipient": "{{ $trigger.createdByEmail }}",
                        "subject": "Purchase Requisition {{ $trigger.documentNumber }} Ready for RFQ",
                        "content": "Purchase Requisition {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) is within standard threshold and ready for RFQ."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_pr_created", "target": "if_pr_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_pr_high_value", "target": "submit_pr_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_pr_high_value", "target": "notify_pr_auto", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildRfqDispatchAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_rfq_sent",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "RFQ_SENT",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_rfq_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "rfqId": "{{ $trigger.documentId }}",
                          "rfqNumber": "{{ $trigger.documentNumber }}",
                          "vendorCount": "{{ $trigger.vendorCount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_rfq_dispatched",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Purchase & Procurement",
                        "recipient": "{{ $trigger.createdByEmail }}",
                        "subject": "RFQ {{ $trigger.documentNumber }} Dispatched to {{ $trigger.vendorCount }} Vendor(s)",
                        "content": "Request for Quotation {{ $trigger.documentNumber }} has been sent to {{ $trigger.vendorCount }} vendor(s). Awaiting supplier quotes."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_rfq_sent", "target": "set_rfq_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_rfq_vars", "target": "notify_rfq_dispatched", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildSupplierQuoteComparisonAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_sq_received",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "SUPPLIER_QUOTE_RECEIVED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_sq_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "quotationId": "{{ $trigger.documentId }}",
                          "quotationNumber": "{{ $trigger.documentNumber }}",
                          "rfqNumber": "{{ $trigger.rfqNumber }}",
                          "vendorName": "{{ $trigger.vendorName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_sq_received",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Purchase & Procurement",
                        "recipient": "{{ $trigger.vendorEmail }}",
                        "subject": "Supplier Quote {{ $trigger.documentNumber }} Received for {{ $trigger.rfqNumber }}",
                        "content": "Vendor {{ $trigger.vendorName }} submitted Supplier Quote {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) for RFQ {{ $trigger.rfqNumber }}. Ready for Purchase Manager comparison."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_sq_received", "target": "set_sq_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_sq_vars", "target": "notify_sq_received", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildPurchaseOrderApprovalFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_po_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "PURCHASE_ORDER_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_po_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000"
                      }
                    },
                    {
                      "id": "submit_po_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 400 },
                      "configuration": {
                        "moduleName": "PURCHASE",
                        "documentType": "PURCHASE_ORDER",
                        "approverRole": "PURCHASE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Purchase Order (> 100000) submitted for Purchase Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_po_confirmed",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 400 },
                      "configuration": {
                        "channelName": "Purchase & Procurement",
                        "recipient": "{{ $trigger.vendorEmail }}",
                        "subject": "Purchase Order {{ $trigger.documentNumber }} Confirmed",
                        "content": "Purchase Order {{ $trigger.documentNumber }} for {{ $trigger.vendorName }} (Amount: {{ $trigger.amount }}) is confirmed and ready for Goods Receipt."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_po_created", "target": "if_po_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_po_high_value", "target": "submit_po_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_po_high_value", "target": "notify_po_confirmed", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildGoodsReceiptStockNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_grn_posted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "GOODS_RECEIPT_POSTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_grn_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "grnId": "{{ $trigger.documentId }}",
                          "grnNumber": "{{ $trigger.documentNumber }}",
                          "vendorName": "{{ $trigger.vendorName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_grn_posted",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Purchase & Procurement",
                        "recipient": "{{ $trigger.vendorEmail }}",
                        "subject": "Goods Receipt {{ $trigger.documentNumber }} Posted & Ready for Invoice Match",
                        "content": "Goods Receipt {{ $trigger.documentNumber }} from {{ $trigger.vendorName }} (Amount: {{ $trigger.amount }}) has been posted to Inventory and is ready for AP Invoice matching."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_grn_posted", "target": "set_grn_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_grn_vars", "target": "notify_grn_posted", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildPurchaseInvoiceApprovalGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_ap_inv_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "AP_INVOICE_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_ap_inv_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.amount > 50000"
                      }
                    },
                    {
                      "id": "submit_ap_inv_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 400 },
                      "configuration": {
                        "moduleName": "PURCHASE",
                        "documentType": "AP_INVOICE",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Purchase Invoice (> 50000) submitted for Finance Manager approval (Created by {{ $trigger.createdByName }})"
                      }
                    },
                    {
                      "id": "notify_ap_inv_ready",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 400 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.vendorEmail }}",
                        "subject": "Purchase Invoice {{ $trigger.documentNumber }} Ready for Payment",
                        "content": "Purchase Invoice {{ $trigger.documentNumber }} from {{ $trigger.vendorName }} (Amount: {{ $trigger.amount }}) is within standard threshold and queued for payment."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_ap_inv_created", "target": "if_ap_inv_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_ap_inv_high_value", "target": "submit_ap_inv_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_ap_inv_high_value", "target": "notify_ap_inv_ready", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildVendorPaymentPostedAckGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_ap_payment_posted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "AP_PAYMENT_POSTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_ap_payment_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "paymentId": "{{ $trigger.documentId }}",
                          "paymentNo": "{{ $trigger.documentNumber }}",
                          "vendorName": "{{ $trigger.vendorName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_ap_payment_ack",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.vendorEmail }}",
                        "subject": "Vendor Payment {{ $trigger.documentNumber }} Posted",
                        "content": "Payment {{ $trigger.documentNumber }} of {{ $trigger.amount }} to {{ $trigger.vendorName }} has been posted to the general ledger."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_ap_payment_posted", "target": "set_ap_payment_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_ap_payment_vars", "target": "notify_ap_payment_ack", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildExpenseRequestApprovalFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_exp_req_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "EXPENSE_REQUEST_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_exp_req_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 180 },
                      "configuration": {
                        "values": {
                          "requestNumber": "{{ $trigger.documentNumber }}",
                          "employeeName": "{{ $trigger.employeeName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "if_exp_req_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 320 },
                      "configuration": {
                        "expression": "$trigger.amount > 25000"
                      }
                    },
                    {
                      "id": "submit_exp_req_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 480 },
                      "configuration": {
                        "moduleName": "EXPENSES",
                        "documentType": "EXPENSE_REQUEST",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Expense Request (> 25000) submitted for Finance Manager approval by {{ $trigger.createdByName }}"
                      }
                    },
                    {
                      "id": "notify_exp_req_standard",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 480 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Expense Request {{ $trigger.documentNumber }} Received",
                        "content": "Expense Request {{ $trigger.documentNumber }} for {{ $trigger.employeeName }} (Amount: {{ $trigger.amount }}) has been recorded within standard threshold."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_exp_req_created", "target": "set_exp_req_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_exp_req_vars", "target": "if_exp_req_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "if_exp_req_high_value", "target": "submit_exp_req_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e4", "source": "if_exp_req_high_value", "target": "notify_exp_req_standard", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildExpenseRequestRejectedNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_exp_req_rejected",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "EXPENSE_REQUEST_REJECTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_exp_req_rejected_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "requestNumber": "{{ $trigger.documentNumber }}",
                          "employeeName": "{{ $trigger.employeeName }}",
                          "rejectionReason": "{{ $trigger.rejectionReason }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_exp_req_rejected",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Expense Request {{ $trigger.documentNumber }} Rejected",
                        "content": "Expense Request {{ $trigger.documentNumber }} for {{ $trigger.employeeName }} (Amount: {{ $trigger.amount }}) was rejected. Reason: {{ $trigger.rejectionReason }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_exp_req_rejected", "target": "set_exp_req_rejected_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_exp_req_rejected_vars", "target": "notify_exp_req_rejected", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildExpenseApprovedFinanceNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_exp_approved",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "EXPENSE_APPROVED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "set_exp_approved_vars",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Variables",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "values": {
                          "claimNo": "{{ $trigger.documentNumber }}",
                          "employeeName": "{{ $trigger.employeeName }}",
                          "amount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_exp_approved_finance",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Expense {{ $trigger.documentNumber }} Approved & Posted",
                        "content": "Expense Claim {{ $trigger.documentNumber }} for {{ $trigger.employeeName }} (Amount: {{ $trigger.amount }}) has been approved and recorded in the general ledger."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_exp_approved", "target": "set_exp_approved_vars", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_exp_approved_vars", "target": "notify_exp_approved_finance", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildReimbursementApprovalAndPayoutNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_reimb_requested",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "REIMBURSEMENT_REQUESTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_reimb_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 15000"
                      }
                    },
                    {
                      "id": "submit_reimb_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "moduleName": "EXPENSES",
                        "documentType": "REIMBURSEMENT",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Reimbursement (> 15000) submitted for Finance Manager approval"
                      }
                    },
                    {
                      "id": "notify_reimb_payout",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Reimbursement {{ $trigger.documentNumber }} Queued for Payout",
                        "content": "Reimbursement {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) has been queued for finance payout processing."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_reimb_requested", "target": "if_reimb_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_reimb_high_value", "target": "submit_reimb_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_reimb_high_value", "target": "notify_reimb_payout", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCreditNoteApprovalFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_credit_note_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "CREDIT_NOTE_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_credit_note_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 50000"
                      }
                    },
                    {
                      "id": "submit_credit_note_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "moduleName": "ACCOUNT",
                        "documentType": "CREDIT_NOTE",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Credit Note (> 50000) submitted for Finance Manager approval"
                      }
                    },
                    {
                      "id": "notify_credit_note_accounts",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Credit Note {{ $trigger.documentNumber }} Created",
                        "content": "Credit Note {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) has been created within standard threshold."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_credit_note_created", "target": "if_credit_note_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_credit_note_high_value", "target": "submit_credit_note_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_credit_note_high_value", "target": "notify_credit_note_accounts", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildDebitNoteApprovalFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_debit_note_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "DEBIT_NOTE_CREATED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_debit_note_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 50000"
                      }
                    },
                    {
                      "id": "submit_debit_note_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Governance: Submit for Approval",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "moduleName": "ACCOUNT",
                        "documentType": "DEBIT_NOTE",
                        "approverRole": "FINANCE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "High-value Debit Note (> 50000) submitted for Finance Manager approval"
                      }
                    },
                    {
                      "id": "notify_debit_note_accounts",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "{{ $trigger.createdByUsername }}",
                        "subject": "Debit Note {{ $trigger.documentNumber }} Created",
                        "content": "Debit Note {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) has been created within standard threshold."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_debit_note_created", "target": "if_debit_note_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_debit_note_high_value", "target": "submit_debit_note_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "if_debit_note_high_value", "target": "notify_debit_note_accounts", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildJournalEntryPostedAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_journal_posted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "ERP Domain Event",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventType": "JOURNAL_ENTRY_POSTED",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "if_journal_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "If / Else Branch",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000"
                      }
                    },
                    {
                      "id": "notify_journal_high_value",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "FINANCE_MANAGER",
                        "subject": "High-Value Journal Entry {{ $trigger.documentNumber }} Posted",
                        "content": "GL Journal Entry {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}, Narration: {{ $trigger.narration }}) exceeded 100000 and is flagged for Finance Manager review."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_journal_posted", "target": "if_journal_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "if_journal_high_value", "target": "notify_journal_high_value", "sourcePort": "true", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMonthlyFinancialStatementDigestGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_monthly_finance_digest",
                      "type": "trigger:schedule",
                      "version": 1,
                      "label": "Schedule (Cron)",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "cronExpression": "0 9 1 * *",
                        "timezone": "Asia/Kolkata"
                      }
                    },
                    {
                      "id": "notify_monthly_finance_digest",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Send Email Notification",
                      "position": { "x": 360, "y": 220 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "OWNER",
                        "subject": "Monthly Financial Statement Review Digest",
                        "content": "Monthly close reminder: Please review Trial Balance, Profit & Loss, Balance Sheet, and Cash Flow statements for the completed period."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_monthly_finance_digest", "target": "notify_monthly_finance_digest", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildGstGstr1Gstr3bFilingReminderGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_gst_filing_schedule",
                      "type": "trigger:schedule",
                      "version": 1,
                      "label": "Monthly Pre-Filing Schedule (10th)",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "cronExpression": "0 9 10 * *",
                        "timezone": "Asia/Kolkata"
                      }
                    },
                    {
                      "id": "transform_gst_filing_summary",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare GSTR-1 & GSTR-3B Context",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "variables": {
                          "complianceArea": "GSTR-1 & GSTR-3B",
                          "filingReminderSummary": "Period {{ $trigger.gstPeriod }}: Taxable {{ $trigger.taxableAmount }}, Output GST {{ $trigger.outputGst }}, Available ITC {{ $trigger.availableItc }}, Net GST Payable {{ $trigger.netGstPayable }}."
                        }
                      }
                    },
                    {
                      "id": "notify_gst_filing_team",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Finance, Accountant & Owner",
                      "position": { "x": 360, "y": 350 },
                      "configuration": {
                        "channelName": "GST & Tax Compliance",
                        "recipient": "FINANCE_MANAGER,ACCOUNTANT,OWNER",
                        "subject": "GSTR-1 & GSTR-3B Monthly Filing Reminder ({{ $trigger.gstPeriod }})",
                        "content": "Action required: Review and file GSTR-1 and GSTR-3B for {{ $trigger.gstPeriod }}. Period {{ $trigger.gstPeriod }}: Taxable {{ $trigger.taxableAmount }}, Output GST {{ $trigger.outputGst }}, Available ITC {{ $trigger.availableItc }}, Net GST Payable {{ $trigger.netGstPayable }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_gst_filing_schedule", "target": "transform_gst_filing_summary", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "transform_gst_filing_summary", "target": "notify_gst_filing_team", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildGstGstr2bItcHsnReconFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_gst_recon_schedule",
                      "type": "trigger:schedule",
                      "version": 1,
                      "label": "Monthly Reconciliation Schedule (14th)",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "cronExpression": "0 10 14 * *",
                        "timezone": "Asia/Kolkata"
                      }
                    },
                    {
                      "id": "transform_gst_recon_checklist",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare GSTR-2B / ITC / HSN Context",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "variables": {
                          "complianceArea": "GSTR-2B, ITC, HSN & Export Returns",
                          "reconChecklist": "GSTR-2B status: {{ $trigger.latestGstr2bStatus }}. Available ITC: {{ $trigger.availableItc }}. Reconcile GSTR-2B vs ITC Report, verify HSN Summary, and prepare Export Returns for {{ $trigger.gstPeriod }}."
                        }
                      }
                    },
                    {
                      "id": "notify_gst_recon_team",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Finance Manager & Accountant",
                      "position": { "x": 360, "y": 350 },
                      "configuration": {
                        "channelName": "GST & Tax Compliance",
                        "recipient": "FINANCE_MANAGER,ACCOUNTANT",
                        "subject": "GSTR-2B, ITC & HSN Reconciliation Window ({{ $trigger.gstPeriod }})",
                        "content": "Monthly GST reconciliation checklist for {{ $trigger.gstPeriod }}: GSTR-2B status {{ $trigger.latestGstr2bStatus }}, Available ITC {{ $trigger.availableItc }}. Reconcile GSTR-2B vs ITC Report, verify HSN Summary, and prepare Export Returns."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_gst_recon_schedule", "target": "transform_gst_recon_checklist", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "transform_gst_recon_checklist", "target": "notify_gst_recon_team", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildGstGstr2bDiscrepancyAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_gstr2b_recon_completed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On GSTR-2B Reconciliation Completed",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "GSTR2B_RECONCILIATION_COMPLETED",
                        "eventType": "GSTR2B_RECONCILIATION_COMPLETED"
                      }
                    },
                    {
                      "id": "cond_gstr2b_has_discrepancy",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Discrepancies Found?",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "condition": "$trigger.mismatchedCount > 0 || $trigger.missingIn2bCount > 0"
                      }
                    },
                    {
                      "id": "notify_gstr2b_mismatch",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Alert Discrepancies",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "channelName": "GST & Tax Compliance",
                        "recipient": "FINANCE_MANAGER,ACCOUNTANT",
                        "subject": "GSTR-2B Discrepancies Detected ({{ $trigger.documentNumber }})",
                        "content": "GSTR-2B reconciliation {{ $trigger.documentNumber }} found {{ $trigger.mismatchedCount }} mismatched and {{ $trigger.missingIn2bCount }} missing-in-2B invoices. Review before claiming ITC."
                      }
                    },
                    {
                      "id": "notify_gstr2b_clean",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Confirm Clean Match",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "GST & Tax Compliance",
                        "recipient": "ACCOUNTANT",
                        "subject": "GSTR-2B Reconciliation Matched ({{ $trigger.documentNumber }})",
                        "content": "GSTR-2B reconciliation {{ $trigger.documentNumber }} completed cleanly with {{ $trigger.matchedCount }} matched invoices."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_gstr2b_recon_completed", "target": "cond_gstr2b_has_discrepancy", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_gstr2b_has_discrepancy", "target": "notify_gstr2b_mismatch", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_gstr2b_has_discrepancy", "target": "notify_gstr2b_clean", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildOpeningStockPostedNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_opening_stock_posted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Opening Stock Posted",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "OPENING_STOCK_POSTED",
                        "eventType": "OPENING_STOCK_POSTED"
                      }
                    },
                    {
                      "id": "set_opening_stock_summary",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare Opening Stock Summary",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "variables": {
                          "openingStockStatus": "POSTED",
                          "summary": "Opening Stock {{ $trigger.documentNumber }} posted (Qty: {{ $trigger.quantity }}, Value: {{ $trigger.amount }})."
                        }
                      }
                    },
                    {
                      "id": "notify_opening_stock_posted",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Inventory & Accounts",
                      "position": { "x": 360, "y": 350 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "INVENTORY_MANAGER,ACCOUNTANT",
                        "subject": "Opening Stock Posted ({{ $trigger.documentNumber }})",
                        "content": "Opening Stock {{ $trigger.documentNumber }} has been posted (Qty: {{ $trigger.quantity }}, Value: {{ $trigger.amount }}) by {{ $trigger.createdByName }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_opening_stock_posted", "target": "set_opening_stock_summary", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_opening_stock_summary", "target": "notify_opening_stock_posted", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildInventoryStockReservationFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_stock_reservation_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Stock Reservation Created",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "STOCK_RESERVATION_CREATED",
                        "eventType": "STOCK_RESERVATION_CREATED"
                      }
                    },
                    {
                      "id": "cond_stock_shortfall",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Insufficient Stock?",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.shortfallQuantity > 0 || $trigger.insufficientStock == true"
                      }
                    },
                    {
                      "id": "notify_stock_shortfall",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Alert Shortfall & Hold",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "INVENTORY_MANAGER,WAREHOUSE_MANAGER",
                        "subject": "Stock Shortfall Alert for Reservation {{ $trigger.documentNumber }}",
                        "content": "Insufficient stock detected for reservation {{ $trigger.documentNumber }} (Shortfall: {{ $trigger.shortfallQuantity }}). Sales order hold applied."
                      }
                    },
                    {
                      "id": "notify_stock_reserved",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Confirm Stock Reserved",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "WAREHOUSE_MANAGER",
                        "subject": "Stock Reserved ({{ $trigger.documentNumber }})",
                        "content": "Stock reservation {{ $trigger.documentNumber }} confirmed cleanly for picking."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_stock_reservation_created", "target": "cond_stock_shortfall", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_stock_shortfall", "target": "notify_stock_shortfall", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_stock_shortfall", "target": "notify_stock_reserved", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildInventoryStockTransferApprovalGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_stock_transfer_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Stock Transfer Created",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "STOCK_TRANSFER_CREATED",
                        "eventType": "STOCK_TRANSFER_CREATED"
                      }
                    },
                    {
                      "id": "cond_transfer_approval_needed",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Requires Approval?",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.totalQuantity > 100 || $trigger.amount > 50000"
                      }
                    },
                    {
                      "id": "submit_transfer_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Submit Transfer for Approval",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "moduleName": "INVENTORY",
                        "documentType": "STOCK_TRANSFER",
                        "approverRole": "WAREHOUSE_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "Inter-warehouse stock transfer {{ $trigger.documentNumber }} requires Warehouse Manager approval."
                      }
                    },
                    {
                      "id": "notify_transfer_standard",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Warehouse Team",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "WAREHOUSE_MANAGER",
                        "subject": "Stock Transfer {{ $trigger.documentNumber }} Dispatched",
                        "content": "Inter-warehouse stock transfer {{ $trigger.documentNumber }} is within standard limits and ready for dispatch."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_stock_transfer_created", "target": "cond_transfer_approval_needed", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_transfer_approval_needed", "target": "submit_transfer_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_transfer_approval_needed", "target": "notify_transfer_standard", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildInventoryStockAdjustmentApprovalGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_stock_adjustment_submitted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Stock Adjustment Submitted",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "STOCK_ADJUSTMENT_SUBMITTED",
                        "eventType": "STOCK_ADJUSTMENT_SUBMITTED"
                      }
                    },
                    {
                      "id": "cond_adjustment_approval_needed",
                      "type": "condition:if",
                      "version": 1,
                      "label": "High-Value or Damage/Loss?",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 25000 || $trigger.adjustmentReason == 'DAMAGE' || $trigger.adjustmentReason == 'LOSS'"
                      }
                    },
                    {
                      "id": "submit_adjustment_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Submit Adjustment for Approval",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "moduleName": "INVENTORY",
                        "documentType": "STOCK_ADJUSTMENT",
                        "approverRole": "INVENTORY_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "Stock adjustment {{ $trigger.documentNumber }} ({{ $trigger.adjustmentReason }}) routed for Inventory Manager approval."
                      }
                    },
                    {
                      "id": "notify_adjustment_standard",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Standard Adjustment",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "INVENTORY_MANAGER",
                        "subject": "Stock Adjustment {{ $trigger.documentNumber }} Recorded",
                        "content": "Stock adjustment {{ $trigger.documentNumber }} (Amount: {{ $trigger.amount }}) has been recorded."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_stock_adjustment_submitted", "target": "cond_adjustment_approval_needed", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_adjustment_approval_needed", "target": "submit_adjustment_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_adjustment_approval_needed", "target": "notify_adjustment_standard", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildInventoryPostingAuditFlowGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_inventory_posting_completed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Inventory Posting Completed",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "INVENTORY_POSTING_COMPLETED",
                        "eventType": "INVENTORY_POSTING_COMPLETED"
                      }
                    },
                    {
                      "id": "set_inventory_posting_audit",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare Posting Audit Payload",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "variables": {
                          "postingStatus": "POSTED",
                          "auditSummary": "Posted {{ $trigger.documentNumber }} ({{ $trigger.movementType }}) to Inventory & GL."
                        }
                      }
                    },
                    {
                      "id": "notify_inventory_posting_audit",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Accounts & Inventory",
                      "position": { "x": 360, "y": 350 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "ACCOUNTANT,INVENTORY_MANAGER",
                        "subject": "Inventory Posting Completed ({{ $trigger.documentNumber }})",
                        "content": "Inventory posting for {{ $trigger.documentNumber }} ({{ $trigger.movementType }}) completed and synced with accounting."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_inventory_posting_completed", "target": "set_inventory_posting_audit", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_inventory_posting_audit", "target": "notify_inventory_posting_audit", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmLeadCreatedAssignAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_crm_lead_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Lead Created",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "LEAD_CREATED",
                        "eventType": "LEAD_CREATED"
                      }
                    },
                    {
                      "id": "set_crm_lead_sla",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Set Lead SLA Context",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "variables": {
                          "slaStatus": "FIRST_TOUCH_PENDING",
                          "leadSummary": "Lead {{ $trigger.leadName }} ({{ $trigger.documentNumber }}) — Score: {{ $trigger.leadScore }}"
                        }
                      }
                    },
                    {
                      "id": "notify_crm_lead_created",
                      "type": "connector:notification",
                      "version": 1,
                      "label": "Notify Sales Manager & Rep",
                      "position": { "x": 360, "y": 350 },
                      "configuration": {
                        "postToChat": false,
                        "moduleName": "CRM",
                        "recipient": "SALES_MANAGER",
                        "subject": "New Lead Created: {{ $trigger.leadName }} ({{ $trigger.documentNumber }})",
                        "content": "First-touch SLA alert: New lead {{ $trigger.leadName }} ({{ $trigger.email }}, {{ $trigger.phone }}) has been assigned. Follow up promptly."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_crm_lead_created", "target": "set_crm_lead_sla", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_crm_lead_sla", "target": "notify_crm_lead_created", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmOpportunityWonNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_crm_opp_won",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Opportunity Won",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "OPPORTUNITY_WON",
                        "eventType": "OPPORTUNITY_WON"
                      }
                    },
                    {
                      "id": "cond_opp_high_value",
                      "type": "condition:if",
                      "version": 1,
                      "label": "High-Value Deal (> 100000)?",
                      "position": { "x": 360, "y": 200 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000"
                      }
                    },
                    {
                      "id": "notify_opp_won_high",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Alert Sales & Accounts",
                      "position": { "x": 580, "y": 380 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "SALES_MANAGER,ACCOUNTANT",
                        "subject": "High-Value Opportunity Won: {{ $trigger.opportunityName }} ({{ $trigger.documentNumber }})",
                        "content": "High-value deal {{ $trigger.opportunityName }} ({{ $trigger.documentNumber }}) won for {{ $trigger.amount }}. Ready for invoicing & onboarding."
                      }
                    },
                    {
                      "id": "notify_opp_won_std",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Confirm Opportunity Won",
                      "position": { "x": 140, "y": 380 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "SALES_MANAGER",
                        "subject": "Opportunity Won: {{ $trigger.opportunityName }}",
                        "content": "Opportunity {{ $trigger.opportunityName }} ({{ $trigger.documentNumber }}) marked WON (Amount: {{ $trigger.amount }})."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_crm_opp_won", "target": "cond_opp_high_value", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_opp_high_value", "target": "notify_opp_won_high", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_opp_high_value", "target": "notify_opp_won_std", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmTaskFollowupAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_crm_task_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On CRM Task Created",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "CRM_TASK_CREATED",
                        "eventType": "CRM_TASK_CREATED"
                      }
                    },
                    {
                      "id": "notify_crm_task_created",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Assignee & Manager",
                      "position": { "x": 360, "y": 210 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "SALES_MANAGER",
                        "subject": "CRM Task Assigned: {{ $trigger.title }}",
                        "content": "New CRM task '{{ $trigger.title }}' (Priority: {{ $trigger.priority }}, Due: {{ $trigger.dueDate }}) has been scheduled."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_crm_task_created", "target": "notify_crm_task_created", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMfgProductionOrderApprovalAndNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_mfg_po_created",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Production Order Created",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "PRODUCTION_ORDER_CREATED",
                        "eventType": "PRODUCTION_ORDER_CREATED"
                      }
                    },
                    {
                      "id": "set_mfg_po_context",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Normalize Production Context",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "mfgModule": "MANUFACTURING",
                          "docNo": "{{ $trigger.documentNumber }}"
                        }
                      }
                    },
                    {
                      "id": "cond_mfg_po_threshold",
                      "type": "condition:if",
                      "version": 1,
                      "label": "High Value or Quantity?",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "expression": "$trigger.amount > 100000 || $trigger.quantity > 500"
                      }
                    },
                    {
                      "id": "submit_mfg_po_approval",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Submit Production Order Approval",
                      "position": { "x": 580, "y": 480 },
                      "configuration": {
                        "moduleName": "MANUFACTURING",
                        "documentType": "PRODUCTION_ORDER",
                        "approverRole": "PRODUCTION_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "amount": "{{ $trigger.amount }}",
                        "comments": "Production Order {{ $trigger.documentNumber }} exceeds threshold and requires Production Manager approval."
                      }
                    },
                    {
                      "id": "notify_mfg_po_standard",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Production & Inventory",
                      "position": { "x": 140, "y": 480 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "PRODUCTION_MANAGER",
                        "subject": "Production Order {{ $trigger.documentNumber }} Scheduled",
                        "content": "Production Order {{ $trigger.documentNumber }} (Qty: {{ $trigger.quantity }}) has been created for {{ $trigger.productName }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_mfg_po_created", "target": "set_mfg_po_context", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_mfg_po_context", "target": "cond_mfg_po_threshold", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "cond_mfg_po_threshold", "target": "submit_mfg_po_approval", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e4", "source": "cond_mfg_po_threshold", "target": "notify_mfg_po_standard", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMfgBomApprovedNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_mfg_bom_approved",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On BOM Approved",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "BOM_APPROVED",
                        "eventType": "BOM_APPROVED"
                      }
                    },
                    {
                      "id": "set_mfg_bom_context",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare BOM Notification",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "bomCode": "{{ $trigger.bomCode }}"
                        }
                      }
                    },
                    {
                      "id": "notify_mfg_bom_approved",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Production & Inventory",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "PRODUCTION_MANAGER",
                        "subject": "BOM {{ $trigger.documentNumber }} Approved",
                        "content": "Bill of Materials {{ $trigger.documentNumber }} ({{ $trigger.productName }}) is approved and ready for production orders."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_mfg_bom_approved", "target": "set_mfg_bom_context", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_mfg_bom_context", "target": "notify_mfg_bom_approved", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMfgMaterialConsumptionAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_mfg_consumption",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Material Consumption Posted",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "MATERIAL_CONSUMPTION_POSTED",
                        "eventType": "MATERIAL_CONSUMPTION_POSTED"
                      }
                    },
                    {
                      "id": "set_mfg_consumption",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare Consumption Summary",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "consumedQty": "{{ $trigger.quantity }}",
                          "wipAmount": "{{ $trigger.amount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_mfg_consumption",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Inventory & Accounts",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "channelName": "Accounts & Billing",
                        "recipient": "INVENTORY_MANAGER",
                        "subject": "Material Consumption Posted for {{ $trigger.documentNumber }}",
                        "content": "Material consumption (Qty: {{ $trigger.quantity }}, Cost: {{ $trigger.amount }}) has been posted for Production Order {{ $trigger.documentNumber }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_mfg_consumption", "target": "set_mfg_consumption", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_mfg_consumption", "target": "notify_mfg_consumption", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMfgBatchQualityHoldAlertGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_mfg_qc_failed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Batch Quality Failed",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "BATCH_QUALITY_FAILED",
                        "eventType": "BATCH_QUALITY_FAILED"
                      }
                    },
                    {
                      "id": "cond_mfg_qc_hold",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Is Quality Hold Required?",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "expression": "$trigger.status == 'FAILED' || $trigger.status == 'REJECTED'"
                      }
                    },
                    {
                      "id": "notify_mfg_qc_escalation",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Escalate to Quality & Production",
                      "position": { "x": 560, "y": 360 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "QUALITY_MANAGER",
                        "subject": "URGENT: Batch {{ $trigger.documentNumber }} Failed QC",
                        "content": "Batch {{ $trigger.documentNumber }} failed quality inspection and has been placed on hold."
                      }
                    },
                    {
                      "id": "notify_mfg_qc_review",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Log QC Inspection Notice",
                      "position": { "x": 160, "y": 360 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "PRODUCTION_MANAGER",
                        "subject": "Batch {{ $trigger.documentNumber }} QC Inspection Recorded",
                        "content": "Quality inspection status ({{ $trigger.status }}) recorded for batch {{ $trigger.documentNumber }}."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_mfg_qc_failed", "target": "cond_mfg_qc_hold", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_mfg_qc_hold", "target": "notify_mfg_qc_escalation", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_mfg_qc_hold", "target": "notify_mfg_qc_review", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildMfgJobCardAndWipCompletionNotifyGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_mfg_wip_completed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On WIP Completed",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "WIP_COMPLETED",
                        "eventType": "WIP_COMPLETED"
                      }
                    },
                    {
                      "id": "set_mfg_wip_summary",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare Finished Goods Summary",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "completedQty": "{{ $trigger.quantity }}",
                          "productionOrder": "{{ $trigger.documentNumber }}"
                        }
                      }
                    },
                    {
                      "id": "notify_mfg_wip_completed",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Production & Inventory",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "channelName": "Inventory & Stock",
                        "recipient": "PRODUCTION_MANAGER",
                        "subject": "Finished Goods Ready: {{ $trigger.documentNumber }}",
                        "content": "Production & WIP for {{ $trigger.documentNumber }} completed (Output Qty: {{ $trigger.quantity }}). Finished goods are ready in inventory."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_mfg_wip_completed", "target": "set_mfg_wip_summary", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_mfg_wip_summary", "target": "notify_mfg_wip_completed", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildHrLeaveRequestedGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_hr_leave_requested",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Leave Request Submitted",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "HR_LEAVE_REQUESTED",
                        "eventType": "HR_LEAVE_REQUESTED"
                      }
                    },
                    {
                      "id": "set_hr_leave_context",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Normalize Leave Request Context",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "hrModule": "HR",
                          "leaveDays": "{{ $trigger.days }}",
                          "leaveRange": "{{ $trigger.startDate }} to {{ $trigger.endDate }}"
                        }
                      }
                    },
                    {
                      "id": "cond_hr_leave_duration",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Extended Leave (> 3 days)?",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "expression": "$trigger.days > 3"
                      }
                    },
                    {
                      "id": "submit_hr_leave_escalation",
                      "type": "erp:approval:submit",
                      "version": 1,
                      "label": "Route to HR Manager Approval",
                      "position": { "x": 580, "y": 480 },
                      "configuration": {
                        "moduleName": "HR",
                        "documentType": "LEAVE_APPLICATION",
                        "approverRole": "HR_MANAGER",
                        "documentId": "{{ $trigger.documentId }}",
                        "documentNumber": "{{ $trigger.documentNumber }}",
                        "comments": "Extended leave request ({{ $trigger.days }} days, {{ $trigger.startDate }} to {{ $trigger.endDate }}) requires HR Manager review."
                      }
                    },
                    {
                      "id": "notify_hr_leave_manager",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Reporting Manager",
                      "position": { "x": 140, "y": 480 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "{{ $trigger.recipientEmail }}",
                        "subject": "Leave Request Submitted by {{ $trigger.employeeName }} ({{ $trigger.days }} days)",
                        "content": "{{ $trigger.employeeName }} requested {{ $trigger.days }} day(s) of leave from {{ $trigger.startDate }} to {{ $trigger.endDate }}. Reason: {{ $trigger.reason }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hr_leave_requested", "target": "set_hr_leave_context", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_hr_leave_context", "target": "cond_hr_leave_duration", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e3", "source": "cond_hr_leave_duration", "target": "submit_hr_leave_escalation", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e4", "source": "cond_hr_leave_duration", "target": "notify_hr_leave_manager", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildHrLeaveDecisionRecordedGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_hr_leave_decision",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Leave Decision Recorded",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "HR_LEAVE_DECISION_RECORDED",
                        "eventType": "HR_LEAVE_DECISION_RECORDED"
                      }
                    },
                    {
                      "id": "notify_hr_leave_decision",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Employee & Team",
                      "position": { "x": 360, "y": 210 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "{{ $trigger.recipientEmail }}",
                        "subject": "Leave Request {{ $trigger.decisionStatus }} ({{ $trigger.startDate }} to {{ $trigger.endDate }})",
                        "content": "Leave request for {{ $trigger.employeeName }} ({{ $trigger.startDate }} to {{ $trigger.endDate }}) has been {{ $trigger.decisionStatus }}. Remarks: {{ $trigger.remarks }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hr_leave_decision", "target": "notify_hr_leave_decision", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildHrAttendanceAnomalyDetectedGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_hr_att_anomaly",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Attendance Anomaly Detected",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "HR_ATTENDANCE_ANOMALY_DETECTED",
                        "eventType": "HR_ATTENDANCE_ANOMALY_DETECTED"
                      }
                    },
                    {
                      "id": "cond_hr_missing_punch",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Missing Punch?",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "expression": "$trigger.anomalyType == 'MISSING_PUNCH'"
                      }
                    },
                    {
                      "id": "notify_hr_missing_punch",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Alert Missing Punch Regularization",
                      "position": { "x": 580, "y": 350 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "{{ $trigger.recipientEmail }}",
                        "subject": "Missing Punch Alert: {{ $trigger.employeeName }} ({{ $trigger.date }})",
                        "content": "Employee {{ $trigger.employeeName }} has an incomplete punch record on {{ $trigger.date }}. Please submit or approve an attendance correction."
                      }
                    },
                    {
                      "id": "notify_hr_late_or_early",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Alert Late / Early Attendance",
                      "position": { "x": 140, "y": 350 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "{{ $trigger.recipientEmail }}",
                        "subject": "Attendance Anomaly ({{ $trigger.anomalyType }}): {{ $trigger.employeeName }}",
                        "content": "Attendance anomaly {{ $trigger.anomalyType }} detected for {{ $trigger.employeeName }} on {{ $trigger.date }} (Late: {{ $trigger.lateMinutes }}m, Early Out: {{ $trigger.earlyDepartureMinutes }}m)."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hr_att_anomaly", "target": "cond_hr_missing_punch", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_hr_missing_punch", "target": "notify_hr_missing_punch", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_hr_missing_punch", "target": "notify_hr_late_or_early", "sourcePort": "false", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildHrPayrollCalculatedGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_hr_payroll_calculated",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Payroll Run Calculated",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "HR_PAYROLL_CALCULATED",
                        "eventType": "HR_PAYROLL_CALCULATED"
                      }
                    },
                    {
                      "id": "set_hr_payroll_calc_summary",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare Pre-Approval Payroll Summary",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "period": "{{ $trigger.period }}",
                          "totalNetPay": "{{ $trigger.totalNetPay }}",
                          "employeeCount": "{{ $trigger.employeeCount }}"
                        }
                      }
                    },
                    {
                      "id": "notify_hr_payroll_review",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Finance & HR Approvers",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "FINANCE_MANAGER",
                        "subject": "Payroll Calculated for {{ $trigger.period }} ({{ $trigger.employeeCount }} employees)",
                        "content": "Payroll Run {{ $trigger.payrollRunId }} for {{ $trigger.period }} has been calculated (Employees: {{ $trigger.employeeCount }}, Total Net Pay: {{ $trigger.totalNetPay }}). Ready for pre-approval review."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hr_payroll_calculated", "target": "set_hr_payroll_calc_summary", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_hr_payroll_calc_summary", "target": "notify_hr_payroll_review", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildHrPayrollFinalizedGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_hr_payroll_finalized",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Payroll Run Finalized",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "HR_PAYROLL_FINALIZED",
                        "eventType": "HR_PAYROLL_FINALIZED"
                      }
                    },
                    {
                      "id": "set_hr_payroll_final_summary",
                      "type": "transform:set",
                      "version": 1,
                      "label": "Prepare GL & Payslip Summary",
                      "position": { "x": 360, "y": 170 },
                      "configuration": {
                        "assignments": {
                          "payrollRunId": "{{ $trigger.payrollRunId }}",
                          "period": "{{ $trigger.period }}",
                          "totalNetPay": "{{ $trigger.totalNetPay }}"
                        }
                      }
                    },
                    {
                      "id": "notify_hr_payroll_finalized",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify HR & Finance on Finalization",
                      "position": { "x": 360, "y": 310 },
                      "configuration": {
                        "channelName": "HR & Payroll",
                        "recipient": "HR_MANAGER",
                        "subject": "Payroll Finalized for {{ $trigger.period }} — GL & Payslips Ready",
                        "content": "Payroll Run {{ $trigger.payrollRunId }} ({{ $trigger.period }}, Net Pay: {{ $trigger.totalNetPay }}, Employees: {{ $trigger.employeeCount }}) has been finalized. GL journal posting and HR_PAYSLIPS_READY dispatch are active."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hr_payroll_finalized", "target": "set_hr_payroll_final_summary", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "set_hr_payroll_final_summary", "target": "notify_hr_payroll_finalized", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmQualifiedLeadToAccountAndContactGraph() {
        return """
                {
                  "schemaVersion": "1.0",
                  "nodes": [
                    {
                      "id": "trigger_crm_lead_qualified",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Lead Qualified",
                      "position": { "x": 360, "y": 40 },
                      "configuration": {
                        "eventName": "LEAD_QUALIFIED",
                        "eventType": "LEAD_QUALIFIED"
                      }
                    },
                    {
                      "id": "cond_crm_b2b_lead",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Has Company Name (B2B)?",
                      "position": { "x": 360, "y": 190 },
                      "configuration": {
                        "expression": "$trigger.companyName != null && $trigger.companyName != ''"
                      }
                    },
                    {
                      "id": "action_crm_create_account",
                      "type": "erp:crm:account:create",
                      "version": 1,
                      "label": "Create / Link CRM Account",
                      "position": { "x": 580, "y": 340 },
                      "configuration": {
                        "documentType": "CRM_ACCOUNT",
                        "accountName": "{{ $trigger.companyName }}",
                        "email": "{{ $trigger.email }}",
                        "phone": "{{ $trigger.phone }}",
                        "ownerUserId": "{{ $trigger.assignedTo }}"
                      }
                    },
                    {
                      "id": "action_crm_create_b2b_contact",
                      "type": "erp:crm:contact:create",
                      "version": 1,
                      "label": "Create / Link B2B Contact",
                      "position": { "x": 580, "y": 490 },
                      "configuration": {
                        "documentType": "CRM_CONTACT",
                        "accountId": "{{ $prev.accountId }}",
                        "firstName": "{{ $trigger.firstName }}",
                        "lastName": "{{ $trigger.lastName }}",
                        "name": "{{ $trigger.name }}",
                        "email": "{{ $trigger.email }}",
                        "phone": "{{ $trigger.phone }}",
                        "ownerUserId": "{{ $trigger.assignedTo }}"
                      }
                    },
                    {
                      "id": "notify_crm_b2b_converted",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Assigned Sales Rep (B2B)",
                      "position": { "x": 580, "y": 640 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "SALES_MANAGER",
                        "subject": "Qualified B2B Lead {{ $trigger.name }} Linked to Account {{ $trigger.companyName }}",
                        "content": "Qualified Lead {{ $trigger.name }} ({{ $trigger.email }}) has been linked to Account {{ $trigger.companyName }} and Contact."
                      }
                    },
                    {
                      "id": "action_crm_create_individual_contact",
                      "type": "erp:crm:contact:create",
                      "version": 1,
                      "label": "Create / Link Individual Contact",
                      "position": { "x": 140, "y": 340 },
                      "configuration": {
                        "documentType": "CRM_CONTACT",
                        "firstName": "{{ $trigger.firstName }}",
                        "lastName": "{{ $trigger.lastName }}",
                        "name": "{{ $trigger.name }}",
                        "email": "{{ $trigger.email }}",
                        "phone": "{{ $trigger.phone }}",
                        "ownerUserId": "{{ $trigger.assignedTo }}"
                      }
                    },
                    {
                      "id": "notify_crm_individual_converted",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Assigned Sales Rep (Individual)",
                      "position": { "x": 140, "y": 490 },
                      "configuration": {
                        "channelName": "Quotations & Sales",
                        "recipient": "SALES_MANAGER",
                        "subject": "Qualified Individual Lead {{ $trigger.name }} Added to Contacts",
                        "content": "Qualified Lead {{ $trigger.name }} ({{ $trigger.email }}) has been added to Contacts."
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_crm_lead_qualified", "target": "cond_crm_b2b_lead", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_crm_b2b_lead", "target": "action_crm_create_account", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "action_crm_create_account", "target": "action_crm_create_b2b_contact", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e4", "source": "action_crm_create_b2b_contact", "target": "notify_crm_b2b_converted", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e5", "source": "cond_crm_b2b_lead", "target": "action_crm_create_individual_contact", "sourcePort": "false", "targetPort": "default" },
                    { "id": "e6", "source": "action_crm_create_individual_contact", "target": "notify_crm_individual_converted", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmOpportunityStageFollowupGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_opp_stage_event",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "Opportunity Created or Stage Changed",
                      "position": { "x": 80, "y": 80 },
                      "configuration": {
                        "eventName": "OPPORTUNITY_CREATED,OPPORTUNITY_STAGE_CHANGED",
                        "eventType": "OPPORTUNITY_STAGE_CHANGED",
                        "documentType": "OPPORTUNITY",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "cond_stage_qualification",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Stage: Qualification?",
                      "position": { "x": 80, "y": 230 },
                      "configuration": {
                        "expression": "$trigger.stageName == 'Qualification'"
                      }
                    },
                    {
                      "id": "task_qualification",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Task: Discovery & Qualification Call",
                      "position": { "x": 420, "y": 230 },
                      "configuration": {
                        "title": "Discovery & qualification call",
                        "description": "Auto-scheduled discovery call for deal {{ $trigger.opportunityTitle }}",
                        "taskType": "CALL",
                        "priority": "HIGH",
                        "dueInDays": 2,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    },
                    {
                      "id": "cond_stage_needs_analysis",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Stage: Needs Analysis?",
                      "position": { "x": 80, "y": 380 },
                      "configuration": {
                        "expression": "$trigger.stageName == 'Needs Analysis'"
                      }
                    },
                    {
                      "id": "task_needs_analysis",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Task: Requirement Gathering",
                      "position": { "x": 420, "y": 380 },
                      "configuration": {
                        "title": "Requirement gathering & solution mapping",
                        "description": "Map requirements & solution fit for {{ $trigger.opportunityTitle }}",
                        "taskType": "MEETING",
                        "priority": "MEDIUM",
                        "dueInDays": 2,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    },
                    {
                      "id": "cond_stage_proposal",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Stage: Proposal / Quote?",
                      "position": { "x": 80, "y": 530 },
                      "configuration": {
                        "expression": "$trigger.stageName == 'Proposal / Quote'"
                      }
                    },
                    {
                      "id": "task_proposal",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Task: Prepare Proposal / Quote",
                      "position": { "x": 420, "y": 530 },
                      "configuration": {
                        "title": "Prepare and send proposal / quotation",
                        "description": "Draft and share commercial quotation for {{ $trigger.opportunityTitle }}",
                        "taskType": "TODO",
                        "priority": "HIGH",
                        "dueInDays": 3,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    },
                    {
                      "id": "cond_stage_negotiation",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Stage: Negotiation?",
                      "position": { "x": 80, "y": 680 },
                      "configuration": {
                        "expression": "$trigger.stageName == 'Negotiation'"
                      }
                    },
                    {
                      "id": "task_negotiation",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Task: Follow Up & Close Terms",
                      "position": { "x": 420, "y": 680 },
                      "configuration": {
                        "title": "Follow up on proposal & close terms",
                        "description": "Negotiate commercial terms and close {{ $trigger.opportunityTitle }}",
                        "taskType": "FOLLOW_UP",
                        "priority": "HIGH",
                        "dueInDays": 2,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    },
                    {
                      "id": "cond_stage_closed_won",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Stage: Closed Won?",
                      "position": { "x": 80, "y": 830 },
                      "configuration": {
                        "expression": "$trigger.stageName == 'Closed Won'"
                      }
                    },
                    {
                      "id": "task_closed_won",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Task: Sales Order & Onboarding",
                      "position": { "x": 420, "y": 830 },
                      "configuration": {
                        "title": "Handover to Sales Order & onboarding",
                        "description": "Complete Sales Order handover & customer onboarding for {{ $trigger.opportunityTitle }}",
                        "taskType": "TODO",
                        "priority": "HIGH",
                        "dueInDays": 1,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_opp_stage_event", "target": "cond_stage_qualification", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_stage_qualification", "target": "task_qualification", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "cond_stage_qualification", "target": "cond_stage_needs_analysis", "sourcePort": "false", "targetPort": "default" },
                    { "id": "e4", "source": "cond_stage_needs_analysis", "target": "task_needs_analysis", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e5", "source": "cond_stage_needs_analysis", "target": "cond_stage_proposal", "sourcePort": "false", "targetPort": "default" },
                    { "id": "e6", "source": "cond_stage_proposal", "target": "task_proposal", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e7", "source": "cond_stage_proposal", "target": "cond_stage_negotiation", "sourcePort": "false", "targetPort": "default" },
                    { "id": "e8", "source": "cond_stage_negotiation", "target": "task_negotiation", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e9", "source": "cond_stage_negotiation", "target": "cond_stage_closed_won", "sourcePort": "false", "targetPort": "default" },
                    { "id": "e10", "source": "cond_stage_closed_won", "target": "task_closed_won", "sourcePort": "true", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmNewLeadInstantFollowupGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_new_lead",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "CRM Lead Created",
                      "position": { "x": 120, "y": 80 },
                      "configuration": {
                        "eventName": "CRM_LEAD_CREATED",
                        "eventType": "CRM_LEAD_CREATED",
                        "documentType": "LEAD",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "task_first_call",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "First Call Task (+2h)",
                      "position": { "x": 120, "y": 240 },
                      "configuration": {
                        "title": "First call with {{ $trigger.fullName }}",
                        "description": "Reach out to {{ $trigger.fullName }} ({{ $trigger.sourceName }}) within 2 hours.",
                        "taskType": "CALL",
                        "priority": "HIGH",
                        "dueOffset": "+2h",
                        "entityType": "LEAD",
                        "entityId": "{{ $trigger.leadId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_new_lead", "target": "task_first_call", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmHotLeadPriorityAlertGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_hot_lead",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "CRM Lead Created",
                      "position": { "x": 120, "y": 80 },
                      "configuration": {
                        "eventName": "CRM_LEAD_CREATED",
                        "eventType": "CRM_LEAD_CREATED",
                        "documentType": "LEAD",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "cond_hot_score",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Score >= 70?",
                      "position": { "x": 120, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.score >= 70"
                      }
                    },
                    {
                      "id": "task_hot_demo",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Schedule Discovery Demo",
                      "position": { "x": 360, "y": 360 },
                      "configuration": {
                        "title": "Hot Lead: Schedule discovery demo with {{ $trigger.fullName }}",
                        "description": "High-intent lead (Score: {{ $trigger.score }}). Book discovery demo immediately.",
                        "taskType": "MEETING",
                        "priority": "HIGH",
                        "dueOffset": "+1h",
                        "entityType": "LEAD",
                        "entityId": "{{ $trigger.leadId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    },
                    {
                      "id": "act_hot_note",
                      "type": "erp:crm:activity:log",
                      "version": 1,
                      "label": "Log Hot Lead Qualification",
                      "position": { "x": 360, "y": 500 },
                      "configuration": {
                        "activityType": "NOTE",
                        "entityType": "LEAD",
                        "entityId": "{{ $trigger.leadId }}",
                        "subject": "Auto-qualified as Hot Lead",
                        "notes": "Auto-qualified as Hot Lead (Score: {{ $trigger.score }})"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_hot_lead", "target": "cond_hot_score", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_hot_score", "target": "task_hot_demo", "sourcePort": "true", "targetPort": "default" },
                    { "id": "e3", "source": "task_hot_demo", "target": "act_hot_note", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmOpportunityProposalFollowupGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_opp_proposal",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "Opportunity Stage Changed",
                      "position": { "x": 120, "y": 80 },
                      "configuration": {
                        "eventName": "CRM_OPPORTUNITY_STAGE_CHANGED",
                        "eventType": "CRM_OPPORTUNITY_STAGE_CHANGED",
                        "documentType": "OPPORTUNITY",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "cond_proposal_stage",
                      "type": "condition:if",
                      "version": 1,
                      "label": "Proposal or Negotiation?",
                      "position": { "x": 120, "y": 220 },
                      "configuration": {
                        "expression": "$trigger.newStage == 'Proposal / Quote' || $trigger.newStage == 'Negotiation' || $trigger.newStage == 'PROPOSAL' || $trigger.newStage == 'NEGOTIATION'"
                      }
                    },
                    {
                      "id": "task_proposal_followup",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Proposal Follow-Up Task (+2d)",
                      "position": { "x": 360, "y": 360 },
                      "configuration": {
                        "title": "Follow up on proposal & pricing for {{ $trigger.title }}",
                        "description": "Review commercial proposal and pricing terms with prospect.",
                        "taskType": "FOLLOW_UP",
                        "priority": "HIGH",
                        "dueOffset": "+2d",
                        "dueInDays": 2,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_opp_proposal", "target": "cond_proposal_stage", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_proposal_stage", "target": "task_proposal_followup", "sourcePort": "true", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmLeadConvertedKickoffGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_lead_converted",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "CRM Lead Converted",
                      "position": { "x": 120, "y": 80 },
                      "configuration": {
                        "eventName": "CRM_LEAD_CONVERTED",
                        "eventType": "CRM_LEAD_CONVERTED",
                        "documentType": "LEAD",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "act_converted_kickoff",
                      "type": "erp:crm:activity:log",
                      "version": 1,
                      "label": "Log Conversion Kickoff",
                      "position": { "x": 120, "y": 230 },
                      "configuration": {
                        "activityType": "NOTE",
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "subject": "Lead converted to Opportunity",
                        "notes": "Lead converted to Opportunity"
                      }
                    },
                    {
                      "id": "task_converted_qual",
                      "type": "erp:crm:task:create",
                      "version": 1,
                      "label": "Qualification Call (+1d)",
                      "position": { "x": 120, "y": 380 },
                      "configuration": {
                        "title": "Qualification call for {{ $trigger.title }}",
                        "description": "Initial qualification call after lead conversion.",
                        "taskType": "CALL",
                        "priority": "HIGH",
                        "dueOffset": "+1d",
                        "dueInDays": 1,
                        "entityType": "OPPORTUNITY",
                        "entityId": "{{ $trigger.opportunityId }}",
                        "assignedTo": "{{ $trigger.ownerId }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_lead_converted", "target": "act_converted_kickoff", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "act_converted_kickoff", "target": "task_converted_qual", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmIntegrationSyncFailureAlertGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_crm_sync_failed",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On Integration Sync Failed",
                      "position": { "x": 120, "y": 60 },
                      "configuration": {
                        "eventName": "CRM_INTEGRATION_SYNC_FAILED",
                        "eventType": "CRM_INTEGRATION_SYNC_FAILED",
                        "documentType": "INTEGRATION",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "notify_crm_sync_failed",
                      "type": "connector:email",
                      "version": 1,
                      "label": "Notify Sales Manager & Admin",
                      "position": { "x": 120, "y": 220 },
                      "configuration": {
                        "to": "SALES_MANAGER,ADMIN",
                        "subject": "CRM Integration Sync Failed: {{ $trigger.channelName }} ({{ $trigger.channelType }})",
                        "body": "Channel {{ $trigger.channelName }} ({{ $trigger.channelType }}) failed to sync at {{ $trigger.timestamp }}. Error: {{ $trigger.errorMessage }}"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_crm_sync_failed", "target": "notify_crm_sync_failed", "sourcePort": "default", "targetPort": "default" }
                  ]
                }
                """;
    }

    private String buildCrmInboundChannelLeadIntakeGraph() {
        return """
                {
                  "nodes": [
                    {
                      "id": "trigger_inbound_channel_lead",
                      "type": "trigger:event",
                      "version": 1,
                      "label": "On External Channel Lead Created",
                      "position": { "x": 120, "y": 60 },
                      "configuration": {
                        "eventName": "CRM_LEAD_CREATED",
                        "eventType": "CRM_LEAD_CREATED",
                        "documentType": "LEAD",
                        "filterExpression": ""
                      }
                    },
                    {
                      "id": "cond_external_channel",
                      "type": "condition:if",
                      "version": 1,
                      "label": "External Channel?",
                      "position": { "x": 120, "y": 210 },
                      "configuration": {
                        "expression": "$trigger.sourceName == 'FACEBOOK_LEAD_ADS' || $trigger.sourceName == 'INSTAGRAM' || $trigger.sourceName == 'INDIAMART' || $trigger.sourceName == 'TRADEINDIA' || $trigger.sourceName == 'WEBHOOK'"
                      }
                    },
                    {
                      "id": "act_log_inbound_intake",
                      "type": "erp:crm:activity:log",
                      "version": 1,
                      "label": "Log Channel Intake Activity",
                      "position": { "x": 40, "y": 370 },
                      "configuration": {
                        "activityType": "NOTE",
                        "entityType": "LEAD",
                        "entityId": "{{ $trigger.leadId }}",
                        "subject": "Lead captured via {{ $trigger.sourceName }}",
                        "notes": "Lead captured via {{ $trigger.sourceName }} ({{ $trigger.fullName }})"
                      }
                    }
                  ],
                  "edges": [
                    { "id": "e1", "source": "trigger_inbound_channel_lead", "target": "cond_external_channel", "sourcePort": "default", "targetPort": "default" },
                    { "id": "e2", "source": "cond_external_channel", "target": "act_log_inbound_intake", "sourcePort": "true", "targetPort": "default" }
                  ]
                }
                """;
    }
}
