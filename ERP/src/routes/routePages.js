import { lazy } from "react";

// ─── Auth Pages ───────────────────────────────────────────────────────────────
export const Login = lazy(() => import("../features/auth/pages/Login"));
export const AdminLogin = lazy(() => import("../features/auth/pages/AdminLogin"));
export const ForgotPassword = lazy(
  () => import("../features/auth/pages/ForgotPassword"),
);
export const ResetPassword = lazy(
  () => import("../features/auth/pages/ResetPassword"),
);
export const VerifyEmail = lazy(() => import("../features/auth/pages/VerifyEmail"));
export const Register = lazy(() => import("../features/auth/pages/Register"));
export const AuthCallback = lazy(() => import("../features/auth/pages/AuthCallback"));
export const QuotationAcceptancePage = lazy(() => import("../features/sales/pages/QuotationAcceptancePage"));
export const NotAuthorized = lazy(() => import("../pages/NotAuthorized"));
export const NotFound = lazy(() => import("../pages/NotFound"));

// ─── Public Landing & SaaS Trial ──────────────────────────────────────────────
export const LandingPage = lazy(() => import("../pages/public/LandingPage"));
export const TrialSignupPage = lazy(() => import("../pages/public/TrialSignupPage"));
export const PrivacyPolicyPage = lazy(() => import("../pages/public/PrivacyPolicyPage"));
export const TermsOfServicePage = lazy(() => import("../pages/public/TermsOfServicePage"));
export const DataDeletionPage = lazy(() => import("../pages/public/DataDeletionPage"));
export const SubscriptionPage = lazy(() => import("../pages/subscription/SubscriptionPage"));

// ─── Company Selection ────────────────────────────────────────────────────────
export const CompanySelect = lazy(
  () => import("../features/company-management/pages/CompanySelect"),
);

// ─── Super Admin ──────────────────────────────────────────────────────────────
export const CompanyList = lazy(
  () => import("../features/company-management/pages/CompanyList"),
);
export const CompanyModules = lazy(
  () => import("../features/company-management/pages/CompanyModules"),
);
export const CompanyModuleManagement = lazy(
  () => import("../features/company-management/pages/CompanyModuleManagement"),
);
export const CompanyModuleDetailsPage = lazy(
  () => import("../features/company-management/pages/CompanyModuleDetails"),
);

// ─── Organization Management (Super Admin) ────────────────────────────────────
export const OrganizationList = lazy(
  () => import("../features/super-admin/pages/OrganizationList"),
);
export const OrganizationDetails = lazy(
  () => import("../features/super-admin/pages/OrganizationDetails"),
);
export const ProvisionOrganization = lazy(
  () => import("../features/super-admin/pages/ProvisionOrganization"),
);
export const PlatformWorkflowTemplatesPage = lazy(
  () => import("../features/super-admin/pages/PlatformWorkflowTemplatesPage"),
);
export const PlatformRoleTemplatesPage = lazy(
  () => import("../features/super-admin/pages/PlatformRoleTemplatesPage"),
);
export const GlobalIntegrationProvidersPage = lazy(
  () => import("../features/sales-crm/pages/GlobalIntegrationProvidersPage"),
);
export const GlobalCrmDefaultsPage = lazy(
  () => import("../features/sales-crm/pages/GlobalCrmDefaultsPage"),
);
export const PlatformUserManualPage = lazy(
  () => import("../features/super-admin/pages/PlatformUserManualPage"),
);
export const SuperAdminSettingsPage = lazy(
  () => import("../features/super-admin/pages/SuperAdminSettingsPage"),
);

// ─── Dashboard ────────────────────────────────────────────────────────────────
export const Dashboard = lazy(() => import("../features/dashboard/pages/Dashboard"));
export const SuperAdminDashboard = lazy(
  () => import("../features/dashboard/pages/SuperAdminDashboard"),
);
export const AccountDashboard = lazy(
  () => import("../features/account/pages/AccountDashboard"),
);
export const AdminDashboard = lazy(
  () => import("../features/admin/pages/AdminDashboard"),
);
export const OwnerDashboard = lazy(
  () => import("../features/dashboard/pages/OwnerDashboard"),
);
export const SystemLogsPage = lazy(
  () => import("../features/admin/pages/SystemLogsPage"),
);

// ─── Users / Roles / Modules / Sessions / Portal ─────────────────────────────
export const UserList = lazy(() => import("../features/users/pages/UserList"));
export const UserDetails = lazy(() => import("../features/users/pages/UserDetails"));
export const RoleList = lazy(() => import("../features/roles/pages/RoleList"));
export const ModuleList = lazy(() => import("../features/modules/pages/ModuleList"));
export const FeatureList = lazy(() => import("../features/modules/pages/FeatureList"));
export const PermissionList = lazy(() => import("../features/modules/pages/PermissionList"));
export const RolePermissionsSettings = lazy(() => import("../pages/settings/RolePermissionsSettings"));
export const UserPermissionsSettings = lazy(() => import("../pages/settings/UserPermissionsSettings"));
export const ModuleDetails = lazy(
  () => import("../features/modules/pages/ModuleDetails"),
);
export const ModuleRoutesList = lazy(
  () => import("../features/modules/pages/ModuleRoutesList"),
);

export const PortalAccess = lazy(
  () => import("../features/portal-access/pages/PortalAccessList"),
);
export const SessionList = lazy(
  () => import("../features/sessions/pages/SessionList"),
);

// ─── Company Management ───────────────────────────────────────────────────────
export const CompanyDashboard = lazy(
  () => import("../features/company-management/pages/CompanyDashboard"),
);
export const CompanyDetails = lazy(
  () => import("../features/company-management/pages/CompanyDetails"),
);

// ─── Finance & Accounting ─────────────────────────────────────────────────────
export const FinanceDashboard = lazy(
  () => import("../features/finance/pages/FinanceDashboard"),
);
export const GeneralLedger = lazy(
  () => import("../features/finance/pages/GeneralLedger"),
);
export const AccountsPayable = lazy(
  () => import("../features/finance/pages/AccountsPayable"),
);
export const ExpenseTracking = lazy(
  () => import("../features/finance/pages/ExpenseTracking"),
);
export const BudgetManagement = lazy(
  () => import("../features/finance/pages/BudgetManagement"),
);
export const GstReportPage = lazy(
  () => import("../features/gst-reports/pages/GstReportPage"),
);
export const ExportReportsPage = lazy(
  () => import("../features/gst-reports/pages/ExportReportsPage"),
);
export const Gstr2bHistoryPage = lazy(
  () => import("../features/gst-reports/pages/Gstr2bHistoryPage"),
);
export const FinancialReports = lazy(
  () => import("../features/finance/pages/FinancialReports"),
);

export const CreditNotes = lazy(() => import("../features/finance/pages/CreditNotes"));
export const CreditNoteDetails = lazy(
  () => import("../features/finance/pages/CreditNoteDetails"),
);
export const DebitNotes = lazy(() => import("../features/finance/pages/DebitNotes"));
export const DebitNoteDetails = lazy(
  () => import("../features/finance/pages/DebitNoteDetails"),
);
export const ReceiptVouchers = lazy(
  () => import("../features/finance/pages/ReceiptVouchers"),
);
export const ReceiptVoucherDetails = lazy(
  () => import("../features/finance/pages/ReceiptVoucherDetails"),
);
export const AccountCategories = lazy(() => import("../features/finance/pages/AccountCategories"));
export const AccountCategoryDetails = lazy(() => import("../features/finance/pages/AccountCategoryDetails"));
export const AccountGroups = lazy(() => import("../features/finance/pages/AccountGroups"));
export const AccountGroupDetails = lazy(() => import("../features/finance/pages/AccountGroupDetails"));
export const ChartOfAccounts = lazy(
  () => import("../features/finance/pages/ChartOfAccounts"),
);
export const LedgerDetails = lazy(
  () => import("../features/finance/pages/LedgerDetails"),
);
export const TrialBalance = lazy(
  () => import("../features/finance/pages/TrialBalance"),
);
export const ProfitLoss = lazy(() => import("../features/finance/pages/ProfitLoss"));
export const BalanceSheet = lazy(
  () => import("../features/finance/pages/BalanceSheet"),
);

export const JournalEntries = lazy(() => import("../features/finance/pages/JournalEntries"));
export const JournalEntryDetails = lazy(() => import("../features/finance/pages/JournalEntryDetails"));
export const JournalLines = lazy(() => import("../features/finance/pages/JournalLines"));
export const JournalLineDetails = lazy(() => import("../features/finance/pages/JournalLineDetails"));
export const JournalLinesByJournal = lazy(() => import("../features/finance/pages/JournalLinesByJournal"));
export const JournalLinesByAccount = lazy(() => import("../features/finance/pages/JournalLinesByAccount"));
export const LedgerView = lazy(() => import("../features/finance/pages/LedgerView"));
export const BankAccounts = lazy(
  () => import("../features/finance/pages/BankAccounts"),
);
export const BankAccountDetails = lazy(
  () => import("../features/finance/pages/BankAccountDetails"),
);
export const BankTransactions = lazy(
  () => import("../features/finance/pages/BankTransactions"),
);
export const BankTransactionDetails = lazy(
  () => import("../features/finance/pages/BankTransactionDetails"),
);
export const ApPayments = lazy(
  () => import("../features/finance/pages/ApPayments"),
);
export const ApPaymentDetails = lazy(
  () => import("../features/finance/pages/ApPaymentDetails"),
);
export const BankReconciliation = lazy(
  () => import("../features/finance/pages/BankReconciliation"),
);
export const BankLedger = lazy(
  () => import("../features/finance/pages/BankLedger"),
);
export const BudgetHeaders = lazy(
  () => import("../features/finance/pages/BudgetHeaders"),
);
export const BudgetLines = lazy(() => import("../features/finance/pages/BudgetLines"));

export const FiscalYears = lazy(() => import("../features/finance/pages/FiscalYears"));
export const AccountingPeriods = lazy(() => import("../features/finance/pages/AccountingPeriods"));
export const AccountingPeriodDetails = lazy(() => import("../features/finance/pages/AccountingPeriodDetails"));
export const GstSlabs = lazy(() => import("../features/finance/pages/GstSlabs"));
export const GstSlabDetails = lazy(() => import("../features/finance/pages/GstSlabDetails"));
export const HsnSac = lazy(() => import("../features/finance/pages/HsnSac"));
export const HsnSacDetails = lazy(() => import("../features/finance/pages/HsnSacDetails"));
export const FiscalYearDetails = lazy(() => import("../features/finance/pages/FiscalYearDetails"));
export const BudgetHeaderDetails = lazy(() => import("../features/finance/pages/BudgetHeaderDetails"));
export const BudgetLineDetails = lazy(() => import("../features/finance/pages/BudgetLineDetails"));
export const BudgetVarianceReport = lazy(() => import("../features/finance/pages/BudgetVarianceReport"));
export const HsnReport = lazy(() => import("../features/finance/pages/HsnReport"));
export const SacReport = lazy(() => import("../features/finance/pages/SacReport"));
export const GstStateMaster = lazy(() => import("../features/finance/pages/GstStateMaster"));
export const GstStateMasterDetails = lazy(() => import("../features/finance/pages/GstStateMasterDetails"));
export const GstRegistrations = lazy(() => import("../features/finance/pages/GstRegistrations"));
export const GstRegistrationsDetails = lazy(() => import("../features/finance/pages/GstRegistrationsDetails"));

// ─── HR & Employee ────────────────────────────────────────────────────────────
export const HRDashboard = lazy(() => import("../features/hr/pages/HRDashboard"));
export const EmployeeProfile = lazy(
  () => import("../features/hr/pages/EmployeeProfile"),
);
export const EmployeeList = lazy(() => import("../features/hr/pages/EmployeeList"));
export const AttendancePage = lazy(
  () => import("../features/hr/pages/AttendancePage"),
);
export const LeaveManagement = lazy(
  () => import("../features/hr/pages/LeaveManagement"),
);
export const PayrollPage = lazy(() => import("../features/hr/pages/PayrollPage"));
export const RecruitmentPage = lazy(
  () => import("../features/hr/pages/RecruitmentPage"),
);
export const PerformanceReview = lazy(
  () => import("../features/hr/pages/PerformanceReview"),
);
export const ShiftScheduling = lazy(
  () => import("../features/hr/pages/ShiftScheduling"),
);



// ─── Workflow & Approvals ─────────────────────────────────────────────────────
export const WorkflowManagementPage = lazy(
  () => import("../features/workflows/pages/WorkflowManagementPage"),
);
export const ApprovalRequestsPage = lazy(
  () => import("../features/workflows/pages/ApprovalRequestsPage"),
);
export const DynamicWorkflowPage = lazy(
  () => import("../features/workflows/pages/DynamicWorkflowPage"),
);
export const AutomationListPage = lazy(
  () => import("../features/automation-builder/pages/AutomationListPage"),
);
export const AutomationEditorPage = lazy(
  () => import("../features/automation-builder/pages/AutomationEditorPage"),
);
export const AutomationExecutionsPage = lazy(
  () => import("../features/automation-builder/pages/AutomationExecutionsPage"),
);
export const AutomationExecutionDetailPage = lazy(
  () => import("../features/automation-builder/pages/AutomationExecutionDetailPage"),
);

// ─── Inventory Management ─────────────────────────────────────────────────────
// All inventory routes are registered in SharedCompanyRoutes.jsx and rendered
// under both the tenant ("/") and super-admin ("/company/:companyId") layouts.
// No direct lazy imports are needed here.

// ─── Sales & CRM ──────────────────────────────────────────────────────────────
export const SalesCRMDashboard = lazy(
  () => import("../features/sales/pages/SalesCRMDashboard"),
);
export const CustomerManagement = lazy(
  () => import("../features/account/pages/CustomerManagement"),
);
export const CustomerDetails = lazy(
  () => import("../features/account/pages/CustomerDetails"),
);
export const LeadTracking = lazy(() => import("../features/sales/pages/LeadTracking"));
export const QuotationsPage = lazy(
  () => import("../features/sales/pages/QuotationsPage"),
);
export const QuotationDetails = lazy(
  () => import("../features/sales/pages/QuotationDetails"),
);
export const SalesOrders = lazy(
  () => import("../features/sales/pages/SalesOrdersPage"),
);
export const CustomerCommunication = lazy(
  () => import("../features/sales/pages/CustomerCommunication"),
);
export const SalesAnalytics = lazy(
  () => import("../features/sales/pages/SalesAnalytics"),
);
export const SalesInvoices = lazy(
  () => import("../features/sales/pages/SalesInvoices"),
);
export const SalesInvoiceDetails = lazy(
  () => import("../features/sales/pages/SalesInvoiceDetails"),
);

// ─── Purchase Management ──────────────────────────────────────────────────────
export const PurchaseDashboard = lazy(
  () => import("../features/purchase/pages/PurchaseDashboard"),
);
export const VendorManagement = lazy(
  () => import("../features/account/pages/VendorManagement"),
);
export const VendorDetails = lazy(
  () => import("../features/account/pages/VendorDetails"),
);
export const PurchaseRequests = lazy(
  () => import("../features/purchase/pages/PurchaseRequests"),
);
export const PurchaseRequisitionDetail = lazy(
  () => import("../features/purchase/pages/PurchaseRequisitionDetail"),
);
export const PurchaseRequisitionForm = lazy(
  () => import("../features/purchase/pages/PurchaseRequisitionForm"),
);
export const PurchaseRequisitionStandalone = lazy(
  () => import("../features/purchase/pages/PurchaseRequisitionStandalone"),
);
export const RFQs = lazy(() => import("../features/purchase/pages/RFQs"));
export const RFQForm = lazy(() => import("../features/purchase/pages/RFQForm"));
export const RFQDetail = lazy(() => import("../features/purchase/pages/RFQDetail"));
export const PurchaseOrders = lazy(
  () => import("../features/purchase/pages/PurchaseOrders"),
);
export const PurchaseOrderCreate = lazy(
  () => import("../features/purchase/pages/PurchaseOrderCreate"),
);
export const PurchaseOrderDetails = lazy(
  () => import("../features/purchase/pages/PurchaseOrderDetails"),
);
export const SupplierQuotations = lazy(
  () => import("../features/purchase/pages/SupplierQuotations"),
);
export const SupplierQuotationForm = lazy(
  () => import("../features/purchase/pages/SupplierQuotationForm"),
);
export const SupplierQuotationStandalone = lazy(
  () => import("../features/purchase/pages/SupplierQuotationStandalone"),
);
export const SupplierQuotationDetail = lazy(
  () => import("../features/purchase/pages/SupplierQuotationDetail"),
);
export const QuotationComparison = lazy(
  () => import("../features/purchase/pages/QuotationComparison"),
);
export const GoodsReceipts = lazy(
  () => import("../features/purchase/pages/GoodsReceipts"),
);
export const ApprovalWorkflow = lazy(
  () => import("../features/purchase/pages/ApprovalWorkflow"),
);
export const PaymentVouchers = lazy(
  () => import("../features/purchase/pages/PaymentVouchers"),
);
export const PaymentVoucherDetails = lazy(
  () => import("../features/purchase/pages/PaymentVoucherDetails"),
);
export const APInvoices = lazy(() => import("../features/purchase/pages/APInvoices"));
export const APInvoiceDetails = lazy(
  () => import("../features/purchase/pages/APInvoiceDetails"),
);
export const APPayments = lazy(() => import("../features/purchase/pages/APPayments"));

// ─── Manufacturing (Keep unchanged) ───────────────────────────────────────────
export const ManufacturingDashboard = lazy(
  () => import("../features/manufacturing/pages/ManufacturingDashboard"),
);
export const ProductionPage = lazy(
  () => import("../features/manufacturing/pages/ProductionPage"),
);
export const BatchesPage = lazy(
  () => import("../features/manufacturing/pages/BatchesPage"),
);

// ─── Reports & Utility ────────────────────────────────────────────────────────
export const ReportsPage = lazy(() => import("../features/reports/pages/ReportsPage"));
export const ReceivablesReport = lazy(
  () => import("../features/reports/pages/ReceivablesReport"),
);
export const PayablesReport = lazy(
  () => import("../features/reports/pages/PayablesReport"),
);
export const CashFlow = lazy(() => import("../features/finance/pages/CashFlow"));
export const GstReports = lazy(() => import("../features/reports/pages/GstReports"));

export const SettingsPage = lazy(
  () => import("../features/settings/pages/SettingsPage"),
);
export const OrganizationSettingsPage = lazy(
  () => import("../features/settings/pages/OrganizationSettingsPage"),
);
export const AccountWorkflow = lazy(
  () => import("../features/settings/pages/AccountWorkflow"),
);
export const ProfilePage = lazy(() => import("../features/profile/pages/ProfilePage"));
export const AuditLogsPage = lazy(
  () => import("../features/audit/pages/AuditLogsPage"),
);

// ─── System Admin Settings Pages ──────────────────────────────────────────────
export const GeneralSettings = lazy(() => import("../pages/settings/GeneralSettings"));
export const SecuritySettings = lazy(() => import("../pages/settings/SecuritySettings"));
export const NotificationsSettings = lazy(() => import("../pages/settings/NotificationsSettings"));
export const IntegrationsSettings = lazy(() => import("../pages/settings/IntegrationsSettings"));
export const AuditLogsSettings = lazy(() => import("../pages/settings/AuditLogsSettings"));
export const PreferencesSettings = lazy(() => import("../pages/settings/PreferencesSettings"));
export const AppearanceSettings = lazy(() => import("../pages/settings/AppearanceSettings"));
export const UserManualGuidePage = lazy(() => import("../features/settings/pages/UserManualGuidePage"));
export const SubscriptionPlansSettings = lazy(() => import("../pages/settings/SubscriptionPlansSettings"));
export const InventorySettingsPage = lazy(() => import("../pages/settings/InventorySettingsPage"));
export const WorkflowSettingsPage = lazy(() => import("../pages/settings/WorkflowSettingsPage"));
export const CrmSettingsPage = lazy(() => import("../pages/settings/CrmSettingsPage"));
export const SalesSettings = lazy(() => import("../features/finance/pages/SalesSettings"));
