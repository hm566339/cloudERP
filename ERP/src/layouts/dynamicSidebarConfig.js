import {
  LayoutDashboard, Building2, Users, ShieldCheck, Layers, Activity, Globe,
  Settings, LineChart, IndianRupee, UserCheck, Package, ShoppingCart, Store,
  TrendingUp, UserPlus, Clock, BadgeCheck, Truck, ClipboardCheck, Cog, ScrollText,
  Network, BookOpen, Calendar, ArrowLeftRight, PieChart, FileText, CreditCard,
  Tag, User, Target, Warehouse, ScanLine, Factory, PackageOpen, ClipboardList, Boxes,
  ArrowDownCircle, ArrowUpCircle, Calculator, BarChart3, Shield, Database, Box,
  Receipt, FileSpreadsheet, Landmark, Download, Scale3d, ArrowRightLeft, BoxSelect, Lock,
  UserCog, Workflow, FolderTree, MessageSquare, Cable, CheckSquare, Zap, Wallet
} from 'lucide-react';

import {
  CANONICAL_MODULES,
  normalizeModuleName,
  normalizeFeatureCode,
  getEntitledModules,
  hasModule,
  hasFeature,
  hasPermission as checkHasPermission,
  isSystemAdminUser,
  buildAuthContext,
} from '../utils/moduleNormalization.js';

/**
 * Reusable permission check.
 * Supports:
 *   hasPermission(authContext, featureCode, action, moduleName)
 *   hasPermission(featureCode, action) (when context is omitted or bound)
 */
export function hasPermission(authContextOrFeature, featureNameOrAction, actionOrModule, maybeModule) {
  return checkHasPermission(authContextOrFeature, featureNameOrAction, actionOrModule, maybeModule);
}

/**
 * Centralized UI metadata and default navigation configurations for all canonical ERP modules.
 */
export const MODULE_UI_METADATA = {
  [CANONICAL_MODULES.ACCOUNT]: {
    id: 'accounts',
    label: 'Accounts',
    icon: Calculator,
    defaultPath: (base) => `${base}/accounts/dashboard`,
  },
  [CANONICAL_MODULES.INVENTORY]: {
    id: 'inventory',
    label: 'Inventory Management',
    icon: Boxes,
    defaultPath: (base) => `${base}/inventory/dashboard`,
  },
  [CANONICAL_MODULES.CRM]: {
    id: 'sales-crm',
    label: 'Sales & CRM',
    icon: TrendingUp,
    defaultPath: (base) => `${base}/sales-crm/dashboard`,
  },
  [CANONICAL_MODULES.WORKFLOW]: {
    id: 'workflow',
    label: 'Workflow & Approvals',
    icon: Workflow,
    defaultPath: (base) => `/workflows`,
  },
  [CANONICAL_MODULES.SSO]: {
    id: 'admin',
    label: 'SSO & Administration',
    icon: ShieldCheck,
    defaultPath: (base) => `${base}/admin`,
  },
  [CANONICAL_MODULES.PURCHASES]: {
    id: 'purchases',
    label: 'Purchase Management',
    icon: Store,
    defaultPath: (base) => `${base}/purchases`,
  },
  [CANONICAL_MODULES.HR]: {
    id: 'hr',
    label: 'HR & Employees',
    icon: Users,
    defaultPath: (base) => `${base}/hr`,
  },
  [CANONICAL_MODULES.MANUFACTURING]: {
    id: 'manufacturing',
    label: 'Manufacturing',
    icon: Factory,
    defaultPath: (base) => `${base}/manufacturing`,
  },
};

/**
 * System Admin (platform-administration) navigation items.
 * Preserved exactly as existing platform admin layout.
 */
export function getSystemAdminNavigation() {
  return [
    {
      id: 'sa-dashboard',
      label: 'Dashboard',
      path: '/super-admin/dashboard',
      icon: LayoutDashboard,
    },
    {
      id: 'sa-organizations',
      label: 'Organizations',
      icon: Building2,
      path: '/super-admin/organizations',
      children: [
        {
          id: 'sa-orgs-all',
          label: 'All Organizations',
          path: '/super-admin/organizations',
          icon: Building2,
        },
      ],
    },
    {
      id: 'sa-org-management',
      label: 'Org Management',
      icon: UserCog,
      path: '/super-admin/companies',
      children: [
        {
          id: 'sa-org-companies',
          label: 'Companies',
          path: '/super-admin/companies',
          icon: Building2,
        },
      ],
    },
    {
      id: 'sa-platform',
      label: 'Platform',
      icon: Globe,
      path: '/super-admin/modules',
      children: [
        {
          id: 'sa-plat-modules',
          label: 'Modules',
          path: '/super-admin/modules',
          icon: Box,
        },
        {
          id: 'sa-plat-routes',
          label: 'Module Routes',
          path: '/super-admin/module-routes',
          icon: Layers,
        },
        {
          id: 'sa-plat-workflow-templates',
          label: 'Workflow Templates',
          path: '/super-admin/workflow-templates',
          icon: Workflow,
        },
        {
          id: 'sa-plat-role-templates',
          label: 'Role Templates',
          path: '/super-admin/role-templates',
          icon: ShieldCheck,
        },
        {
          id: 'sa-plat-integrations',
          label: 'CRM Providers',
          path: '/super-admin/crm-integrations',
          icon: Cable,
        },
        {
          id: 'sa-plat-crm-defaults',
          label: 'CRM Defaults',
          path: '/super-admin/crm-defaults',
          icon: Settings,
        },
        {
          id: 'sa-plat-user-manual',
          label: 'User Manual',
          path: '/super-admin/user-manual',
          icon: BookOpen,
        },
      ],
    },
    {
      id: 'sa-plans',
      label: 'Subscriptions',
      icon: CreditCard,
      path: '/super-admin/plans',
      children: [
        {
          id: 'sa-plans-catalog',
          label: 'Subscription Plans',
          path: '/super-admin/plans',
          icon: CreditCard,
        },
      ],
    },
    {
      id: 'sa-system-logs',
      label: 'System Logs',
      icon: Activity,
      path: '/super-admin/system-logs',
      children: [
        {
          id: 'sa-logs-view',
          label: 'System Logs',
          path: '/super-admin/system-logs',
          icon: ScrollText,
        },
      ],
    },
  ];
}

/**
 * Raw blueprint generator for each module.
 */
function enrichNodeWithMetadata(item, defaultModuleCode) {
  const modCode = item.moduleCode || defaultModuleCode;
  const featCode = item.featureCode || null;
  const action = item.action || (Array.isArray(item.children) && item.children.length > 0 ? null : 'READ');
  const requiredPermission = item.requiredPermission || (featCode && action ? `${featCode}:${action}` : null);
  const enriched = {
    ...item,
    moduleCode: modCode,
    featureCode: featCode,
    action: action,
    requiredPermission: requiredPermission,
  };
  if (Array.isArray(item.children)) {
    enriched.children = item.children.map((child) => enrichNodeWithMetadata(child, modCode));
  }
  return enriched;
}

function getRawModuleNavigationBlueprint(moduleName, base, authContext) {
  switch (moduleName) {
    case CANONICAL_MODULES.ACCOUNT:
      return [
        {
          id: 'acc-dash',
          label: 'Dashboard',
          path: `${base}/accounts/dashboard`,
          icon: LayoutDashboard,
          featureCode: 'DASHBOARD',
          action: 'READ',
        },
        {
          id: 'acc-masters',
          label: 'Masters',
          icon: Database,
          children: [
            { id: 'acc-cust', label: 'Customers', path: `${base}/accounts/masters/customers`, icon: UserCheck, featureCode: 'CUSTOMERS', action: 'READ' },
            { id: 'acc-vend', label: 'Vendors', path: `${base}/accounts/masters/vendors`, icon: Truck, featureCode: 'VENDORS', action: 'READ' },
            { id: 'acc-coa', label: 'Chart of Accounts', path: `${base}/accounts/masters/ledgers`, icon: BookOpen, featureCode: 'CHART_OF_ACCOUNTS', action: 'READ' },
            { id: 'acc-ag', label: 'Account Groups', path: `${base}/accounts/masters/account-groups`, icon: Network, featureCode: 'ACCOUNT_GROUPS', action: 'READ' },
            { id: 'acc-ac', label: 'Account Categories', path: `${base}/accounts/masters/account-categories`, icon: Layers, featureCode: 'ACCOUNT_CATEGORIES', action: 'READ' },
            { id: 'acc-ap', label: 'Accounting Periods', path: `${base}/accounts/organization/accounting-periods`, icon: Clock, featureCode: 'ACCOUNTING_PERIODS', action: 'READ' },
            { id: 'acc-fy', label: 'Fiscal Years', path: `${base}/accounts/organization/financial-years`, icon: Calendar, featureCode: 'FISCAL_YEARS', action: 'READ' },
            { id: 'acc-ec', label: 'Expense Categories', path: `${base}/accounts/masters/expense-categories`, icon: Tag, featureCode: 'EXPENSE_CATEGORIES', action: 'READ' },
          ],
        },
        {
          id: 'acc-txn',
          label: 'Transactions',
          icon: TrendingUp,
          children: [
            { id: 'acc-txn-sales', label: 'Sales', path: `${base}/accounts/transactions/quotations`, icon: FileText, featureCode: 'SALES_INVOICES', action: 'READ' },
            { id: 'acc-txn-pur', label: 'Purchase', path: `${base}/accounts/transactions/purchase-requisitions`, icon: FileText, featureCode: 'PURCHASE_INVOICES', action: 'READ' },
            { id: 'acc-txn-exp', label: 'Expense', path: `${base}/accounts/transactions/expenses/requests`, icon: Receipt, featureCode: 'EXPENSES', action: 'READ' },
            { id: 'acc-txn-cn', label: 'Credit Notes', path: `${base}/accounts/transactions/credit-notes`, icon: ArrowDownCircle, featureCode: 'CREDIT_NOTES', action: 'READ' },
            { id: 'acc-txn-dn', label: 'Debit Notes', path: `${base}/accounts/transactions/debit-notes`, icon: ArrowUpCircle, featureCode: 'DEBIT_NOTES', action: 'READ' },
            { id: 'acc-txn-jour', label: 'GL Journals', path: `${base}/accounts/transactions/journal`, icon: BookOpen, featureCode: 'GL_JOURNALS', action: 'READ' },
            { id: 'acc-txn-jour-lines', label: 'GL Journal Lines', path: `${base}/accounts/transactions/journal-lines`, icon: FileSpreadsheet, featureCode: 'GL_JOURNAL_LINES', action: 'READ' },
          ],
        },
        {
          id: 'acc-tax',
          label: 'Tax',
          icon: BadgeCheck,
          children: [
            { id: 'acc-tax-gst-master', label: 'GST Master', path: `${base}/accounts/tax/gst-master`, icon: Tag, featureCode: 'GST_MASTER', action: 'READ' },
            { id: 'acc-tax-gst', label: 'GST Slabs', path: `${base}/accounts/masters/gst-slabs`, icon: BadgeCheck, featureCode: 'GST_SLABS', action: 'READ' },
            { id: 'acc-tax-hsn', label: 'HSN / SAC', path: `${base}/accounts/masters/hsn-sac`, icon: Tag, featureCode: 'HSN_SAC', action: 'READ' },
          ],
        },
        {
          id: 'acc-bank',
          label: 'Bank',
          icon: Building2,
          children: [
            { id: 'acc-bnk-acc', label: 'Bank Accounts', path: `${base}/accounts/masters/bank-accounts`, icon: Building2, featureCode: 'BANK_ACCOUNTS', action: 'READ' },
            { id: 'acc-bnk-txns', label: 'Bank Transactions', path: `${base}/accounts/transactions/banking`, icon: ArrowLeftRight, featureCode: 'BANK_TRANSACTIONS', action: 'READ' },
            { id: 'acc-bnk-rec', label: 'Bank Reconciliation', path: `${base}/accounts/transactions/bank-reconciliation`, icon: ClipboardCheck, featureCode: 'BANK_RECONCILIATION', action: 'READ' },
          ],
        },
        {
          id: 'acc-budget',
          label: 'Budget',
          icon: PieChart,
          children: [
            { id: 'acc-bud-hdr', label: 'Budget Headers', path: `${base}/accounts/budget/budget-headers`, icon: Layers, featureCode: 'BUDGET_HEADERS', action: 'READ' },
            { id: 'acc-bud-lin', label: 'Budget Lines', path: `${base}/accounts/budget/budget-lines`, icon: Network, featureCode: 'BUDGET_LINES', action: 'READ' },
          ],
        },
        {
          id: 'acc-reports',
          label: 'Reports',
          icon: LineChart,
          children: [
            { id: 'acc-rep-led', label: 'General Ledger', path: `${base}/accounts/reports/ledger`, icon: BookOpen, featureCode: 'GENERAL_LEDGER', action: 'READ' },
            { id: 'acc-rep-tb', label: 'Trial Balance', path: `${base}/accounts/reports/trial-balance`, icon: FileText, featureCode: 'REPORTS', action: 'READ' },
            { id: 'acc-rep-pl', label: 'Profit & Loss', path: `${base}/accounts/reports/profit-loss`, icon: TrendingUp, featureCode: 'REPORTS', action: 'READ' },
            { id: 'acc-rep-bs', label: 'Balance Sheet', path: `${base}/accounts/reports/balance-sheet`, icon: PieChart, featureCode: 'REPORTS', action: 'READ' },
            { id: 'acc-rep-cf', label: 'Cash Flow', path: `${base}/accounts/reports/cash-flow`, icon: Activity, featureCode: 'REPORTS', action: 'READ' },
            {
              id: 'acc-rep-gst',
              label: 'GST Reports',
              icon: BarChart3,
              path: `${base}/accounts/reports/gst`,
              children: [
                { id: 'acc-rep-gst-gstr1', label: 'GSTR-1', path: `${base}/accounts/reports/gst/gstr1`, icon: FileText, featureCode: 'GST_REPORTS', action: 'READ' },
                { id: 'acc-rep-gst-gstr3b', label: 'GSTR-3B', path: `${base}/accounts/reports/gst/gstr3b`, icon: Receipt, featureCode: 'GST_REPORTS', action: 'READ' },
                { id: 'acc-rep-gst-hsn', label: 'HSN Summary', path: `${base}/accounts/reports/gst/hsn-summary`, icon: FileSpreadsheet, featureCode: 'GST_REPORTS', action: 'READ' },
                { id: 'acc-rep-gst-itc', label: 'ITC Report', path: `${base}/accounts/reports/gst/itc`, icon: Landmark, featureCode: 'GST_REPORTS', action: 'READ' },
                { id: 'acc-rep-gst-gstr2b', label: 'GSTR-2B', path: `${base}/accounts/reports/gst/gstr2b`, icon: FileSpreadsheet, featureCode: 'GST_REPORTS', action: 'READ' },
                { id: 'acc-rep-gst-export', label: 'Export Reports', path: `${base}/accounts/reports/gst/export`, icon: Download, featureCode: 'GST_REPORTS', action: 'EXPORT' },
              ],
            },
          ],
        },
        {
          id: 'acc-settings',
          label: 'Settings',
          icon: Settings,
          children: [
            { id: 'acc-set-aud', label: 'Audit Logs', path: `${base}/accounts/settings/audit-logs`, icon: ScrollText, featureCode: 'AUDIT_LOGS', action: 'READ' },
            { id: 'acc-set-sales', label: 'Sales Settings', path: `${base}/accounts/settings/sales`, icon: Settings, featureCode: 'SETTINGS', action: 'READ' },
            { id: 'acc-set-tax-compliance', label: 'Tax & Compliance', path: `${base}/accounts/settings/tax-compliance`, icon: ShieldCheck, featureCode: 'SETTINGS', action: 'READ' },
          ],
        },
      ];

    case CANONICAL_MODULES.INVENTORY:
      return [
        {
          id: 'inv-dashboard',
          label: 'Dashboard',
          path: `${base}/inventory/dashboard`,
          icon: LayoutDashboard,
          featureCode: 'DASHBOARD',
          action: 'READ',
        },
        {
          id: 'inv-products-group',
          label: 'Products',
          icon: Package,
          children: [
            { id: 'inv-products', label: 'Products', path: `${base}/inventory/products`, icon: Package, featureCode: 'PRODUCTS', action: 'READ' },
            { id: 'inv-product-categories', label: 'Categories', path: `${base}/inventory/product-categories`, icon: FolderTree, featureCode: 'PRODUCT_CATEGORIES', action: 'READ' },
            { id: 'inv-product-uoms', label: 'Units of Measure', path: `${base}/inventory/unit-of-measures`, icon: Scale3d, featureCode: 'UNIT_OF_MEASURES', action: 'READ' },
            { id: 'inv-product-prices', label: 'Product Prices', path: `${base}/inventory/product-prices`, icon: Tag, featureCode: 'PRODUCT_PRICES', action: 'READ' },
            { id: 'inv-product-batches', label: 'Product Batches', path: `${base}/inventory/product-batches`, icon: Box, featureCode: 'PRODUCT_BATCHES', action: 'READ' },
            { id: 'inv-product-serials', label: 'Product Serials', path: `${base}/inventory/product-serials`, icon: ScanLine, featureCode: 'PRODUCT_SERIALS', action: 'READ' },
          ],
        },
        {
          id: 'inv-warehouse-group',
          label: 'Warehouses',
          icon: Warehouse,
          children: [
            { id: 'inv-warehouse', label: 'Warehouses', path: `${base}/inventory/warehouses`, icon: Warehouse, featureCode: 'WAREHOUSES', action: 'READ' },
            { id: 'inv-warehouse-locations', label: 'Warehouse Locations', path: `${base}/inventory/warehouse-locations`, icon: Store, featureCode: 'WAREHOUSE_LOCATIONS', action: 'READ' },
          ],
        },
        {
          id: 'inv-stock-ops-group',
          label: 'Stock Operations',
          icon: Activity,
          children: [
            { id: 'inv-current-stock', label: 'Current Stock', path: `${base}/inventory/stock`, icon: Boxes, featureCode: 'STOCK', action: 'READ' },
            { id: 'inv-stock-movements', label: 'Stock Movements', path: `${base}/inventory/stock-movements`, icon: BoxSelect, featureCode: 'STOCK_MOVEMENTS', action: 'READ' },
            { id: 'inv-transfer', label: 'Stock Transfers', path: `${base}/inventory/stock-transfers`, icon: ArrowLeftRight, featureCode: 'STOCK_TRANSFERS', action: 'READ' },
            { id: 'inv-stock-reservations', label: 'Stock Reservations', path: `${base}/inventory/stock-reservations`, icon: Lock, featureCode: 'STOCK_RESERVATIONS', action: 'READ' },
            { id: 'inv-stock-adjustments', label: 'Stock Adjustments', path: `${base}/inventory/stock-adjustments`, icon: ArrowRightLeft, featureCode: 'STOCK_ADJUSTMENTS', action: 'READ' },
            { id: 'inv-opening-stock', label: 'Opening Stock', path: `${base}/inventory/opening-stock`, icon: PackageOpen, featureCode: 'OPENING_STOCK', action: 'READ' },
          ],
        },
        {
          id: 'inv-control-group',
          label: 'Inventory Control',
          icon: Landmark,
          children: [
            { id: 'inv-valuations', label: 'Inventory Valuation', path: `${base}/inventory/valuations`, icon: Landmark, featureCode: 'INVENTORY_VALUATION', action: 'READ' },
            { id: 'inv-reports', label: 'Inventory Reports', path: `${base}/inventory/reports`, icon: FileText, featureCode: 'INVENTORY_REPORTS', action: 'READ' },
            { id: 'inv-posting', label: 'Inventory Posting', path: `${base}/inventory/inventory-posting`, icon: Receipt, featureCode: 'INVENTORY_POSTING', action: 'READ' },
          ],
        },
      ];

    case CANONICAL_MODULES.CRM:
      return [
        {
          id: 'crm-dashboard',
          label: 'Dashboard',
          path: `${base}/sales-crm/dashboard`,
          icon: LayoutDashboard,
          featureCode: 'DASHBOARD',
          action: 'READ',
        },
        {
          id: 'crm-leads',
          label: 'Leads',
          path: `${base}/sales-crm/leads`,
          icon: UserPlus,
          featureCode: 'LEADS',
          action: 'READ',
        },
        {
          id: 'crm-accounts',
          label: 'Accounts',
          path: `${base}/sales-crm/accounts`,
          icon: Building2,
          featureCode: 'CUSTOMERS',
          action: 'READ',
        },
        {
          id: 'crm-contacts',
          label: 'Contacts',
          path: `${base}/sales-crm/contacts`,
          icon: Users,
          featureCode: 'CUSTOMERS',
          action: 'READ',
        },
        {
          id: 'crm-opportunities',
          label: 'Opportunities',
          path: `${base}/sales-crm/opportunities`,
          icon: Target,
          featureCode: 'CRM_OPPORTUNITIES',
          action: 'READ',
        },
        {
          id: 'crm-quotations',
          label: 'Quotations',
          path: `${base}/sales-crm/quotations`,
          icon: FileText,
          featureCode: 'CRM_QUOTATIONS',
          action: 'READ',
        },
        {
          id: 'crm-tasks-activities',
          label: 'Tasks & Activities',
          path: `${base}/sales-crm/tasks`,
          icon: CheckSquare,
          featureCode: 'CRM_ACTIVITIES',
          action: 'READ',
        },
        {
          id: 'crm-comms',
          label: 'Customer Communication',
          path: `${base}/sales-crm/communications`,
          icon: MessageSquare,
          featureCode: 'CRM_COMMUNICATION',
          action: 'READ',
        },
        {
          id: 'crm-automation',
          label: 'Automation',
          path: `${base}/sales-crm/automation`,
          icon: Activity,
          featureCode: 'CRM_AUTOMATION',
          action: 'READ',
        },
        {
          id: 'crm-integrations-campaigns',
          label: 'Integrations & Campaigns',
          path: `${base}/sales-crm/integrations`,
          icon: Globe,
          featureCode: 'CRM_INTEGRATIONS',
          action: 'READ',
        },
        {
          id: 'crm-settings',
          label: 'Settings',
          path: `${base}/sales-crm/settings`,
          icon: Settings,
          featureCode: 'CRM_SETTINGS',
          action: 'READ',
        },
        // Backward-compatible legacy receivables/finance endpoints
        {
          id: 'crm-orders',
          label: 'Sales Orders',
          path: `${base}/crm/orders`,
          icon: ShoppingCart,
          featureCode: 'ORDERS',
          action: 'READ',
        },
        {
          id: 'crm-invoices',
          label: 'Invoices',
          path: `${base}/crm/invoices`,
          icon: Receipt,
          featureCode: 'SALES_INVOICES',
          action: 'READ',
        },
        {
          id: 'crm-audit',
          label: 'Audit Logs',
          path: `${base}/crm/audit`,
          icon: ScrollText,
          featureCode: 'AUDIT_LOGS',
          action: 'READ',
        },
      ];

    case CANONICAL_MODULES.WORKFLOW:
      return [
        {
          id: 'workflow-automation-builder',
          label: 'Automation Studio',
          path: `/automation`,
          icon: Zap,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
        {
          id: 'workflow-definitions',
          label: 'Workflow Definitions',
          path: `/workflows`,
          icon: Workflow,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
        {
          id: 'workflow-approvals',
          label: 'Workflow & Approvals',
          path: `/workflows`,
          icon: ClipboardCheck,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
        {
          id: 'admin-automation-studio',
          label: 'Automation Studio',
          path: `/automation`,
          icon: Zap,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
        {
          id: 'workflow-approval-requests',
          label: 'Approval Requests',
          path: `/workflows/approvals`,
          icon: ClipboardCheck,
          featureCode: 'WORKFLOW_TASKS',
          action: 'READ',
        },
        {
          id: 'workflow-settings',
          label: 'Workflow Settings',
          path: `/settings/workflow`,
          icon: Settings,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
      ];

    case CANONICAL_MODULES.SSO:
      return [
        {
          id: 'admin-dashboard',
          label: 'Admin Dashboard',
          path: `${base}/admin`,
          icon: LayoutDashboard,
          featureCode: 'DASHBOARD',
          action: 'READ',
        },
        {
          id: 'users',
          label: 'User Management',
          path: `${base}/users`,
          icon: Users,
          featureCode: 'USER_MANAGEMENT',
          action: 'READ',
        },
        {
          id: 'sessions',
          label: 'Session Management',
          path: `${base}/sessions`,
          icon: Activity,
          featureCode: 'SESSION_MANAGEMENT',
          action: 'READ',
        },
        {
          id: 'workflow-approval-requests',
          label: 'Approval Requests',
          path: `/workflows/approvals`,
          icon: ClipboardCheck,
          featureCode: 'WORKFLOW_TASKS',
          action: 'READ',
        },
        {
          id: 'workflow-approvals',
          label: 'Workflow & Approvals',
          path: `/workflows`,
          icon: ClipboardCheck,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
        {
          id: 'admin-automation-studio',
          label: 'Automation Studio',
          path: `/automation`,
          icon: Zap,
          featureCode: 'WORKFLOW_DEFINITIONS',
          action: 'READ',
        },
      ];

    case CANONICAL_MODULES.PURCHASES:
      return [
        { id: 'pur-dashboard', label: 'Purchase Dashboard', path: `${base}/purchases`, icon: LayoutDashboard, featureCode: 'DASHBOARD', action: 'READ' },
        { id: 'pur-requests', label: 'Purchase Requests', path: `/purchase-requisitions`, icon: ClipboardList, featureCode: 'PURCHASE_REQUESTS', action: 'READ' },
        { id: 'pur-orders', label: 'Purchase Orders', path: `/purchase-orders`, icon: ShoppingCart, featureCode: 'PURCHASE_ORDERS', action: 'READ' },
        { id: 'pur-quotes', label: 'Supplier Quotations', path: `/supplier-quotes`, icon: FileText, featureCode: 'SUPPLIER_QUOTATIONS', action: 'READ' },
        { id: 'pur-receipts', label: 'Goods Receipts', path: `/goods-receipts`, icon: ClipboardCheck, featureCode: 'GOODS_RECEIPTS', action: 'READ' },
      ];

    case CANONICAL_MODULES.MANUFACTURING:
      return [
        { id: 'mfg-dash', label: 'Dashboard', path: `${base}/manufacturing/dashboard`, icon: LayoutDashboard, featureCode: 'DASHBOARD', action: 'READ' },
        { id: 'mfg-prod-orders', label: 'Production Orders', path: `${base}/manufacturing/production`, icon: ClipboardList, featureCode: 'PRODUCTION_ORDERS', action: 'READ' },
        { id: 'mfg-boms', label: 'Bill of Materials', path: `${base}/manufacturing/boms`, icon: FileText, featureCode: 'BILL_OF_MATERIALS', action: 'READ' },
        { id: 'mfg-consumption', label: 'Material Consumption', path: `${base}/manufacturing/consumption`, icon: Layers, featureCode: 'MATERIAL_CONSUMPTION', action: 'READ' },
        { id: 'mfg-batches', label: 'Batches & Quality', path: `${base}/manufacturing/batches`, icon: Boxes, featureCode: 'BATCHES', action: 'READ' },
        { id: 'mfg-work-centers', label: 'Work Centers', path: `${base}/manufacturing/work-centers`, icon: Factory, featureCode: 'WORK_CENTERS', action: 'READ' },
        { id: 'mfg-job-cards', label: 'Job Cards', path: `${base}/manufacturing/job-cards`, icon: CheckSquare, featureCode: 'JOB_CARDS', action: 'READ' },
        { id: 'mfg-wip', label: 'WIP Tracking', path: `${base}/manufacturing/wip`, icon: Activity, featureCode: 'WIP_TRACKING', action: 'READ' },
      ];

    case CANONICAL_MODULES.HR:
      return [
        { id: 'hr-dash', label: 'HR Dashboard', path: `${base}/hr/dashboard`, icon: LayoutDashboard, featureCode: 'DASHBOARD', action: 'READ' },
        { id: 'hr-org', label: 'Organization & Shifts', path: `${base}/hr/organization`, icon: Building2, featureCode: 'HR_ORG', action: 'READ' },
        { id: 'hr-employees', label: 'Employees', path: `${base}/hr/employees`, icon: Users, featureCode: 'EMPLOYEES', action: 'READ' },
        { id: 'hr-ess', label: 'ESS & Requests', path: `${base}/hr/ess`, icon: FileText, featureCode: 'ESS', action: 'READ' },
        { id: 'hr-attendance', label: 'Attendance & Biometrics', path: `${base}/hr/attendance`, icon: Clock, featureCode: 'ATTENDANCE', action: 'READ' },
        { id: 'hr-leave', label: 'Leave & Holidays', path: `${base}/hr/leave`, icon: Calendar, featureCode: 'LEAVE', action: 'READ' },
        { id: 'hr-payroll', label: 'Payroll & Statutory', path: `${base}/hr/payroll`, icon: Wallet, featureCode: 'PAYROLL', action: 'READ' },
        { id: 'hr-loans-fnf', label: 'Loans, Advances & F&F', path: `${base}/hr/loans-fnf`, icon: Activity, featureCode: 'PAYROLL', action: 'READ' },
        { id: 'hr-workforce', label: 'Workforce Allocations', path: `${base}/hr/workforce`, icon: Factory, featureCode: 'WORKFORCE', action: 'READ' },
        { id: 'hr-reports', label: 'HR Reports', path: `${base}/hr/reports`, icon: BarChart3, featureCode: 'HR_REPORTS', action: 'READ' },
        { id: 'hr-audit', label: 'HR Audit Logs', path: `${base}/hr/audit-logs`, icon: ShieldCheck, featureCode: 'HR_AUDIT_LOGS', action: 'READ' },
      ];

    case CANONICAL_MODULES.CORE:
      return [];

    default: {
      const dynamicFeatures = (authContext?.features || []).filter((f) => {
        const mod = typeof f === 'object' ? normalizeModuleName(f.moduleName) : '';
        return mod === normalizeModuleName(moduleName) && f.active !== false;
      });
      if (dynamicFeatures.length > 0) {
        return dynamicFeatures.map((f) => {
          const featCode = typeof f === 'string' ? f : (f.featureCode || f.featureName || f.code);
          const featLabel = typeof f === 'object' && f.featureName ? f.featureName : featCode.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
          return {
            id: `${normalizeModuleName(moduleName).toLowerCase()}-${featCode.toLowerCase().replace(/_/g, '-')}`,
            label: featLabel,
            path: `${base}/${normalizeModuleName(moduleName).toLowerCase()}/${featCode.toLowerCase().replace(/_/g, '-')}`,
            icon: Package,
            featureCode: featCode,
            action: 'READ',
          };
        });
      }
      return [];
    }
  }
}

export function getModuleNavigationBlueprint(moduleName, base, normalizedContext) {
  const rawBlueprint = getRawModuleNavigationBlueprint(moduleName, base, normalizedContext);
  return (rawBlueprint || []).map((node) => enrichNodeWithMetadata(node, moduleName));
}

/**
 * Filter an item or recursive group node.
 * Returns null if the item or group is unauthorized or has no surviving children.
 */
function filterNavigationNode(item, authContext, moduleName, canAccessCustom) {
  if (!item) return null;

  // Company Chat is accessed from the top header bar / bell notifications, never in the left sidebar
  if (
    item.featureCode === 'COMMUNICATION_CHAT' ||
    item.id === 'crm-chat' ||
    item.id === 'acc-txn-chat' ||
    String(item.label || '').trim().toLowerCase() === 'company chat'
  ) {
    return null;
  }

  // 1. Group Node (has children)
  if (Array.isArray(item.children) && item.children.length > 0) {
    const filteredChildren = item.children
      .map((child) => filterNavigationNode(child, authContext, moduleName, canAccessCustom))
      .filter(Boolean);

    // Prune empty parent menu
    if (filteredChildren.length === 0) {
      return null;
    }

    return {
      ...item,
      children: filteredChildren,
    };
  }

  // 2. Leaf item authorization check
  const action = item.action || 'READ';
  const featureCode = item.featureCode;

  // Custom checker if supplied
  if (typeof canAccessCustom === 'function') {
    const customAllowed = canAccessCustom(featureCode || moduleName, action, moduleName);
    if (!customAllowed) return null;
  }

  // System admin bypass
  if (isSystemAdminUser(authContext)) {
    return item;
  }

  // Root module dashboards (e.g. admin-dashboard, acc-dash, inv-dashboard, crm-dashboard, mfg-dash)
  // Must belong to an entitled module AND pass module-scoped dashboard/read checks when dashboard permissions exist.
  if (item.id === 'admin-dashboard' || item.id === 'acc-dash' || item.id === 'inv-dashboard' || item.id === 'crm-dashboard' || item.id === 'mfg-dash' || item.id === 'hr-dash' || item.id === 'pur-dash') {
    if (!hasModule(authContext, moduleName)) {
      return null;
    }

    const hasExplicitDashPerm = checkHasPermission(authContext, 'DASHBOARD', 'READ', moduleName) ||
      checkHasPermission(authContext, `${moduleName}_DASHBOARD`, 'READ', moduleName) ||
      checkHasPermission(authContext, moduleName, 'READ', moduleName) ||
      checkHasPermission(authContext, 'ALL', 'READ', moduleName) ||
      checkHasPermission(authContext, 'ALL_MODULES', 'READ', moduleName);

    const hasAnyDashboardInPerms = (authContext?.permissions || []).some((p) => {
      const code = typeof p === 'string' ? p : (p?.featureCode || p?.permissionCode || '');
      return String(code).toUpperCase().includes('DASHBOARD');
    });

    if (hasAnyDashboardInPerms && !hasExplicitDashPerm) {
      return null;
    }
    return item;
  }

  // If a feature code is specified, enforce feature assignment & permission check
  if (featureCode) {
    // A) If features[] is explicitly populated in session, feature must be present and active
    const featuresList = authContext?.features || [];
    const isWorkflowNavItem = item.id?.startsWith('workflow-') || item.id === 'admin-automation-studio';
    if (featuresList.length > 0) {
      let hasFeat = hasFeature(authContext, featureCode, moduleName) ||
        (isWorkflowNavItem && (
          hasFeature(authContext, featureCode, CANONICAL_MODULES.WORKFLOW) ||
          hasFeature(authContext, featureCode) ||
          (featureCode === 'WORKFLOW_DEFINITIONS' && (
            hasFeature(authContext, 'WORKFLOW', CANONICAL_MODULES.WORKFLOW) ||
            hasFeature(authContext, 'WORKFLOW') ||
            hasFeature(authContext, 'WORKFLOW_APPROVALS', CANONICAL_MODULES.WORKFLOW) ||
            hasFeature(authContext, 'CRM_AUTOMATION')
          ))
        ));
      if (!hasFeat && (featureCode === 'SALES_INVOICES' || featureCode === 'QUOTATIONS')) {
        hasFeat = hasFeature(authContext, 'SALES_INVOICES', moduleName) ||
          hasFeature(authContext, 'QUOTATIONS', moduleName) ||
          hasFeature(authContext, 'SALES', moduleName) ||
          hasFeature(authContext, 'SALES_ORDERS', moduleName);
      }
      if (!hasFeat && (featureCode === 'CRM_QUOTATIONS' || (featureCode === 'QUOTATIONS' && moduleName === CANONICAL_MODULES.CRM))) {
        hasFeat = hasFeature(authContext, 'CRM_QUOTATIONS', moduleName) ||
          hasFeature(authContext, 'QUOTATIONS', moduleName);
      }
      if (!hasFeat && (featureCode === 'PURCHASE_INVOICES' || featureCode === 'PURCHASE_REQUISITIONS')) {
        hasFeat = hasFeature(authContext, 'PURCHASE_INVOICES', moduleName) ||
          hasFeature(authContext, 'PURCHASE_REQUISITIONS', moduleName) ||
          hasFeature(authContext, 'PURCHASE_REQUESTS', moduleName) ||
          hasFeature(authContext, 'PURCHASE', moduleName) ||
          hasFeature(authContext, 'PURCHASE_ORDERS', moduleName);
      }
      if (!hasFeat && (featureCode === 'EXPENSES' || featureCode === 'EXPENSE_REQUESTS')) {
        hasFeat = hasFeature(authContext, 'EXPENSES', moduleName) ||
          hasFeature(authContext, 'EXPENSE_REQUESTS', moduleName) ||
          hasFeature(authContext, 'EXPENSE', moduleName);
      }
      if (!hasFeat && (featureCode === 'LEADS' || featureCode === 'CRM_LEADS')) {
        hasFeat = hasFeature(authContext, 'LEADS', moduleName) ||
          hasFeature(authContext, 'CRM_LEADS', moduleName) ||
          hasFeature(authContext, 'CRM', moduleName);
      }
      if (!hasFeat && (featureCode === 'CUSTOMERS' || featureCode === 'CRM_ACCOUNTS')) {
        hasFeat = hasFeature(authContext, 'CUSTOMERS', moduleName) ||
          hasFeature(authContext, 'CRM_ACCOUNTS', moduleName) ||
          hasFeature(authContext, 'CRM', moduleName);
      }
      if (!hasFeat && moduleName === CANONICAL_MODULES.MANUFACTURING) {
        if (featureCode === 'PRODUCTION_ORDERS') {
          hasFeat = hasFeature(authContext, 'MFG_PRODUCTION', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'BILL_OF_MATERIALS') {
          hasFeat = hasFeature(authContext, 'MFG_BOM', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'MATERIAL_CONSUMPTION') {
          hasFeat = hasFeature(authContext, 'MFG_OPERATIONS', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'BATCHES') {
          hasFeat = hasFeature(authContext, 'MFG_BATCHES', moduleName) || hasFeature(authContext, 'MFG_OPERATIONS', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'WORK_CENTERS') {
          hasFeat = hasFeature(authContext, 'MFG_WORK_CENTERS', moduleName) || hasFeature(authContext, 'MFG_OPERATIONS', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'JOB_CARDS') {
          hasFeat = hasFeature(authContext, 'MFG_JOB_CARDS', moduleName) || hasFeature(authContext, 'MFG_OPERATIONS', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        } else if (featureCode === 'WIP_TRACKING') {
          hasFeat = hasFeature(authContext, 'MFG_WIP', moduleName) || hasFeature(authContext, 'MFG_OPERATIONS', moduleName) || hasFeature(authContext, 'MANUFACTURING', moduleName);
        }
      }
      if (!hasFeat) return null;
    }

    // B) Permission check: user MUST have explicit or wildcard permission for this action
    // "Follow the application's established permission semantics. Do not assume that WRITE or DELETE implies READ."
    // "A user missing PRODUCTS:READ cannot see the Products menu item."
    let hasPerm = checkHasPermission(authContext, featureCode, action, moduleName) ||
      (isWorkflowNavItem && (
        checkHasPermission(authContext, featureCode, action, CANONICAL_MODULES.WORKFLOW) ||
        checkHasPermission(authContext, featureCode, action)
      ));
    if (!hasPerm) {
      if (featureCode === 'SALES_INVOICES' || featureCode === 'QUOTATIONS') {
        hasPerm = checkHasPermission(authContext, 'SALES_INVOICES', action, moduleName) ||
          checkHasPermission(authContext, 'QUOTATIONS', action, moduleName) ||
          checkHasPermission(authContext, 'SALES', action, moduleName) ||
          checkHasPermission(authContext, 'SALES_ORDERS', action, moduleName);
      }
      if (featureCode === 'CRM_QUOTATIONS' || (featureCode === 'QUOTATIONS' && moduleName === CANONICAL_MODULES.CRM)) {
        hasPerm = checkHasPermission(authContext, 'CRM_QUOTATIONS', action, moduleName) ||
          checkHasPermission(authContext, 'QUOTATIONS', action, moduleName);
      } else if (featureCode === 'PURCHASE_INVOICES' || featureCode === 'PURCHASE_REQUISITIONS') {
        hasPerm = checkHasPermission(authContext, 'PURCHASE_INVOICES', action, moduleName) ||
          checkHasPermission(authContext, 'PURCHASE_REQUISITIONS', action, moduleName) ||
          checkHasPermission(authContext, 'PURCHASE_REQUESTS', action, moduleName) ||
          checkHasPermission(authContext, 'PURCHASE', action, moduleName) ||
          checkHasPermission(authContext, 'PURCHASE_ORDERS', action, moduleName);
      } else if (featureCode === 'EXPENSES' || featureCode === 'EXPENSE_REQUESTS') {
        hasPerm = checkHasPermission(authContext, 'EXPENSES', action, moduleName) ||
          checkHasPermission(authContext, 'EXPENSE_REQUESTS', action, moduleName) ||
          checkHasPermission(authContext, 'EXPENSE', action, moduleName);
      } else if (featureCode === 'EXPENSE_CATEGORIES') {
        hasPerm = checkHasPermission(authContext, 'EXPENSES', action, moduleName);
      } else if (featureCode === 'GST_STATE_MASTER' || featureCode === 'GST_REGISTRATIONS') {
        hasPerm = checkHasPermission(authContext, 'GST_MASTER', action, moduleName);
      } else if (featureCode === 'ORDERS') {
        hasPerm = checkHasPermission(authContext, 'SALES_ORDERS', action, moduleName);
      } else if (featureCode === 'LEADS' || featureCode === 'CRM_LEADS') {
        hasPerm = checkHasPermission(authContext, 'LEADS', action, moduleName) ||
          checkHasPermission(authContext, 'CRM_LEADS', action, moduleName) ||
          checkHasPermission(authContext, 'CRM', action, moduleName);
      } else if (featureCode === 'CUSTOMERS' || featureCode === 'CRM_ACCOUNTS') {
        hasPerm = checkHasPermission(authContext, 'CUSTOMERS', action, moduleName) ||
          checkHasPermission(authContext, 'CRM_ACCOUNTS', action, moduleName) ||
          checkHasPermission(authContext, 'CRM', action, moduleName);
      } else if (featureCode === 'QUOTATIONS' || featureCode === 'CRM_QUOTATIONS') {
        hasPerm = checkHasPermission(authContext, 'CRM_QUOTATIONS', action, moduleName) ||
          checkHasPermission(authContext, 'QUOTATIONS', action, moduleName);
      } else if (featureCode === 'SALES_ORDERS') {
        hasPerm = checkHasPermission(authContext, 'ORDERS', action, moduleName);
      } else if (featureCode === 'UNIT_OF_MEASURES') {
        hasPerm = checkHasPermission(authContext, 'PRODUCT_UOMS', action, moduleName);
      } else if (featureCode === 'PRODUCT_UOMS') {
        hasPerm = checkHasPermission(authContext, 'UNIT_OF_MEASURES', action, moduleName);
      } else if (featureCode === 'PURCHASE_REQUESTS') {
        hasPerm = checkHasPermission(authContext, 'PURCHASE_REQUISITIONS', action, moduleName);
      } else if (featureCode === 'PURCHASE_REQUISITIONS') {
        hasPerm = checkHasPermission(authContext, 'PURCHASE_REQUESTS', action, moduleName);
      } else if (moduleName === CANONICAL_MODULES.MANUFACTURING) {
        if (featureCode === 'PRODUCTION_ORDERS') {
          hasPerm = checkHasPermission(authContext, 'MFG_PRODUCTION', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'BILL_OF_MATERIALS') {
          hasPerm = checkHasPermission(authContext, 'MFG_BOM', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'MATERIAL_CONSUMPTION') {
          hasPerm = checkHasPermission(authContext, 'MFG_OPERATIONS', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'BATCHES') {
          hasPerm = checkHasPermission(authContext, 'MFG_BATCHES', action, moduleName) ||
            checkHasPermission(authContext, 'MFG_OPERATIONS', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'WORK_CENTERS') {
          hasPerm = checkHasPermission(authContext, 'MFG_WORK_CENTERS', action, moduleName) ||
            checkHasPermission(authContext, 'MFG_OPERATIONS', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'JOB_CARDS') {
          hasPerm = checkHasPermission(authContext, 'MFG_JOB_CARDS', action, moduleName) ||
            checkHasPermission(authContext, 'MFG_OPERATIONS', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        } else if (featureCode === 'WIP_TRACKING') {
          hasPerm = checkHasPermission(authContext, 'MFG_WIP', action, moduleName) ||
            checkHasPermission(authContext, 'MFG_OPERATIONS', action, moduleName) ||
            checkHasPermission(authContext, 'MANUFACTURING', action, moduleName);
        }
      } else if (featureCode === 'WORKFLOW_TASKS' || item.id === 'workflow-approval-requests') {
        hasPerm = checkHasPermission(authContext, 'WORKFLOW_TASKS', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'APPROVAL_REQUESTS', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'APPROVALS', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'WORKFLOW_TASKS', 'APPROVE', CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'APPROVAL_REQUESTS', 'APPROVE', CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'WORKFLOW_APPROVE', 'APPROVE', CANONICAL_MODULES.WORKFLOW);
      } else if (featureCode === 'WORKFLOW_DEFINITIONS' || item.id === 'workflow-approvals' || item.id === 'admin-automation-studio') {
        hasPerm = checkHasPermission(authContext, 'WORKFLOW_DEFINITIONS', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'WORKFLOW', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'WORKFLOW_APPROVALS', action, CANONICAL_MODULES.WORKFLOW) ||
          checkHasPermission(authContext, 'CRM_AUTOMATION', action) ||
          checkHasPermission(authContext, 'WORKFLOW_VIEW', 'READ', CANONICAL_MODULES.WORKFLOW);
      } else if (moduleName === CANONICAL_MODULES.SSO && (featureCode === 'USER_MANAGEMENT' || featureCode === 'ROLE_MANAGEMENT')) {
        const shortCode = featureCode === 'USER_MANAGEMENT' ? 'USER' : 'ROLE';
        hasPerm = checkHasPermission(authContext, shortCode, action, moduleName);
      }
    }

    if (!hasPerm) {
      return null;
    }
  } else {
    // No specific featureCode on leaf: check parent module read access
    const hasModRead = checkHasPermission(authContext, moduleName, 'READ', moduleName) ||
      checkHasPermission(authContext, 'ALL', 'READ') ||
      checkHasPermission(authContext, 'ALL_MODULES', 'READ');
    if (!hasModRead) {
      return null;
    }
  }

  return item;
}

/**
 * Builds the fully dynamic role-based ERP sidebar navigation tree.
 * Sourced directly from the authenticated user's API response.
 *
 * @param {Object} options
 * @param {Object} options.authContext - Normalized or raw auth context from Redux/SSO
 * @param {string} [options.userRole] - User role
 * @param {string|number} [options.companyId] - Currently selected company ID
 * @param {boolean} [options.isSuperAdminGlobal] - Whether user is in Super Admin global console
 * @param {Function} [options.canAccess] - Optional custom permission evaluator
 * @param {Array} [options.permissions] - Optional permissions override
 * @returns {Array} List of top-level navigation sections with authorized child items
 */
export function buildDynamicSidebar({
  authContext = {},
  userRole = null,
  companyId = null,
  isSuperAdminGlobal = false,
  canAccess = null,
  permissions = null,
} = {}) {
  // ── 1. Resolve Target Company Context ──────────────────────────────────────
  const targetCompanyId = companyId || authContext?.activeCompanyId || authContext?.currentCompany?.id || null;
  const normalizedContext = buildAuthContext(authContext, targetCompanyId);
  if (permissions && Array.isArray(permissions)) {
    normalizedContext.permissions = permissions;
  }

  const isSysAdmin = isSystemAdminUser(normalizedContext);
  if (isSuperAdminGlobal && isSysAdmin) {
    return getSystemAdminNavigation();
  }

  // ── 2. Guard against missing or blocked session ────────────────────────────
  if (normalizedContext.accessMode === 'BLOCKED') {
    return [];
  }

  // ── 3. Identify active entitled modules from API response ──────────────────
  const entitledModules = getEntitledModules(normalizedContext);
  if (!entitledModules || entitledModules.length === 0) {
    return [];
  }

  const effectiveCompanyId = companyId || normalizedContext.activeCompanyId || normalizedContext.currentCompany?.id || null;
  const base = effectiveCompanyId ? `/company/${effectiveCompanyId}` : '';
  const links = [];

  // Deduplicate and preserve order
  const uniqueModules = Array.from(new Set(entitledModules));

  for (const moduleName of uniqueModules) {
    const normalizedMod = normalizeModuleName(moduleName);
    // Workflow & Approvals and CORE platform utilities should not appear as top-level sections in the left sidebar
    if (
      moduleName === CANONICAL_MODULES.WORKFLOW ||
      normalizedMod === CANONICAL_MODULES.WORKFLOW ||
      moduleName === CANONICAL_MODULES.CORE ||
      normalizedMod === CANONICAL_MODULES.CORE
    ) {
      continue;
    }

    const meta = MODULE_UI_METADATA[moduleName] || {
      id: moduleName.toLowerCase().replace(/[^a-z0-9]/g, '-'),
      label: moduleName.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()),
      icon: Layers,
      defaultPath: (b) => `${b}/${moduleName.toLowerCase().replace(/[^a-z0-9]/g, '-')}`,
    };

    const blueprint = getModuleNavigationBlueprint(moduleName, base, normalizedContext);
    if (!blueprint || blueprint.length === 0) continue;

    const filteredChildren = blueprint
      .map((item) => filterNavigationNode(item, normalizedContext, moduleName, canAccess))
      .filter(Boolean);

    // "Do not show empty parent menus after filtering."
    // If a module has no authorized child navigation items, omit the entire module.
    if (filteredChildren.length === 0) {
      continue;
    }

    // Deduplicate items within the module
    const seenItemKeys = new Set();
    const deduplicatedChildren = [];
    for (const child of filteredChildren) {
      const key = `${child.id}::${child.path || ''}`;
      if (!seenItemKeys.has(key)) {
        seenItemKeys.add(key);
        deduplicatedChildren.push(child);
      }
    }

    if (deduplicatedChildren.length === 0) {
      continue;
    }

    // If the only surviving child is the generic root dashboard and user has no module-scoped DASHBOARD permission,
    // the parent module must not appear because all its children/features are inaccessible (Rule 4).
    const isOnlyRootDashboard = deduplicatedChildren.length === 1 &&
      (deduplicatedChildren[0].id === 'admin-dashboard' || deduplicatedChildren[0].id === 'acc-dash' || deduplicatedChildren[0].id === 'inv-dashboard' || deduplicatedChildren[0].id === 'crm-dashboard' || deduplicatedChildren[0].id === 'mfg-dash' || deduplicatedChildren[0].id === 'hr-dash' || deduplicatedChildren[0].id === 'pur-dash');
    if (isOnlyRootDashboard) {
      const hasExplicitDash = checkHasPermission(normalizedContext, 'DASHBOARD', 'READ', moduleName) ||
        checkHasPermission(normalizedContext, `${moduleName}_DASHBOARD`, 'READ', moduleName) ||
        checkHasPermission(normalizedContext, moduleName, 'READ', moduleName) ||
        checkHasPermission(normalizedContext, 'ALL', 'READ', moduleName) ||
        checkHasPermission(normalizedContext, 'ALL_MODULES', 'READ', moduleName);
      if (!hasExplicitDash) {
        continue;
      }
    }

    links.push({
      id: meta.id,
      label: meta.label,
      icon: meta.icon,
      path: meta.defaultPath(base),
      children: deduplicatedChildren,
    });
  }

  return links;
}

/**
 * Reusable utility to obtain authorized navigation tree for any authenticated context.
 */
export function getAuthorizedNavigation(authContext = {}, options = {}) {
  const currentCompany = authContext?.currentCompany || options?.currentCompany;
  const companyId = options?.companyId || currentCompany?.id || currentCompany?.code || authContext?.activeCompanyId || null;
  const userRole = options?.userRole || authContext?.user?.role || 'employee';
  const isSuperAdminGlobal = Boolean(options?.isSuperAdminGlobal);

  return buildDynamicSidebar({
    authContext,
    userRole,
    companyId,
    isSuperAdminGlobal,
    canAccess: options?.canAccess,
    permissions: options?.permissions || authContext?.permissions,
  });
}
