import React, { useMemo, useState, useEffect } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { Zap } from 'lucide-react';
import { useRoutePath } from '../../hooks/useRoutePath';
import { useAuth } from '../../hooks/useAuth';
import { documentFlowApi } from '../../api/common/documentFlow.api';
import { automationApi } from '../../features/automation-builder/api/automationApi';
import {
  resolveSalesWorkflowNavigation,
  extractWorkflowsList,
  getCachedModuleTabs,
  setCachedModuleTabs,
  WORKFLOWS_UPDATED_EVENT,
} from './salesWorkflowTabOrdering.js';
import { resolveTabAutomations } from './tabAutomationResolver.js';
import {
  salesTabs,
  purchaseTabs,
  expenseTabs,
  accountingTabs,
  crmCoreTabs,
  crmIntegrationsCampaignsTabs,
  crmTasksActivitiesTabs,
  securityTabs,
  userTabs,
  gstTabs,
  gstMasterTabs,
  inventoryTabs,
  manufacturingTabs,
  hrTabs,
  DOC_TYPE_TO_KEY,
  detectModuleFromTabs,
} from './tabConfig.js';

export {
    salesTabs,
    purchaseTabs,
    expenseTabs,
    accountingTabs,
    crmCoreTabs,
    crmIntegrationsCampaignsTabs,
    crmTasksActivitiesTabs,
    securityTabs,
    userTabs,
    gstTabs,
    gstMasterTabs,
    inventoryTabs,
    manufacturingTabs,
    hrTabs,
    DOC_TYPE_TO_KEY,
    detectModuleFromTabs,
  };

export default function ModuleTabs({ tabs = salesTabs, module, activeKey, activeTab, onTabChange }) {
  const location = useLocation();
  const navigate = useNavigate();
  const { companyId: routeCompanyId } = useParams();
  const { activeCompanyId } = useAuth();
  const { buildPath } = useRoutePath();

  const effectiveCompanyId = routeCompanyId || activeCompanyId || null;
  const detectedModule = module || detectModuleFromTabs(tabs);
  const [dynamicState, setDynamicState] = useState(() =>
    getCachedModuleTabs(effectiveCompanyId, detectedModule)
  );

  useEffect(() => {
    if (!detectedModule) {
      setDynamicState(null);
      return;
    }

    // Immediately switch to company-scoped cache or default fallback to prevent cross-company flash
    const cached = getCachedModuleTabs(effectiveCompanyId, detectedModule);
    setDynamicState(cached);

    let isMounted = true;

    const loadNavigationConfig = async () => {
      try {
        const supportsAutomationBadges = ['SALES', 'PURCHASE', 'EXPENSES', 'ACCOUNT', 'GST_MASTER', 'INVENTORY', 'CRM', 'MANUFACTURING', 'HR'].includes(detectedModule);
        const requests = [documentFlowApi.getTabs(detectedModule, effectiveCompanyId)];
        if (supportsAutomationBadges) {
          requests.push(
            automationApi.getWorkflows({
              status: 'ACTIVE',
              size: 200,
              companyId: effectiveCompanyId || undefined,
            })
          );
        }

        const [flowResult, workflowsResult] = await Promise.allSettled(requests);
        if (!isMounted) return;

        const flowTabs =
          flowResult?.status === 'fulfilled' ? (flowResult.value?.tabs || []) : [];
        const activeWorkflows =
          workflowsResult?.status === 'fulfilled'
            ? extractWorkflowsList(workflowsResult.value)
            : [];
        const automationsByTabKey = resolveTabAutomations(activeWorkflows);

        if (detectedModule === 'SALES') {
          const resolved = resolveSalesWorkflowNavigation({
            defaultTabs: tabs,
            documentFlowTabs: flowTabs,
            activeWorkflows,
          });
          const enriched = { ...resolved, automationsByTabKey };
          setCachedModuleTabs(effectiveCompanyId, detectedModule, enriched);
          setDynamicState(enriched);
          return;
        }

        if (flowTabs.length > 0) {
          const tabMap = new Map();
          tabs.forEach((t) => {
            tabMap.set(t.key, t);
          });

          const ordered = [];
          flowTabs.forEach((item) => {
            if (item.isActive === false) return;
            const mappedKey = DOC_TYPE_TO_KEY[item.documentType] || item.key;
            const existing = tabMap.get(mappedKey);
            if (existing) {
              ordered.push({
                ...existing,
                label: item.label || existing.label,
                orderIndex: item.orderIndex,
              });
              tabMap.delete(mappedKey);
            }
          });

          // Append any non-document tabs that remain in tabMap (e.g. analytical/reporting tabs)
          tabMap.forEach((v) => ordered.push(v));

          if (ordered.length > 0) {
            const resolved = { tabs: ordered, nextStepByTabKey: {}, automationsByTabKey };
            setCachedModuleTabs(effectiveCompanyId, detectedModule, resolved);
            setDynamicState(resolved);
            return;
          }
        }

        if (Object.keys(automationsByTabKey).length > 0) {
          const resolved = { tabs, nextStepByTabKey: {}, automationsByTabKey };
          setCachedModuleTabs(effectiveCompanyId, detectedModule, resolved);
          setDynamicState(resolved);
        } else {
          setDynamicState(null);
        }
      } catch {
        // Fallback gracefully to default static tabs on network error or missing config
      }
    };

    loadNavigationConfig();

    const handleWorkflowsUpdated = (event) => {
      const updatedCompanyId = event?.detail?.companyId;
      if (!updatedCompanyId || !effectiveCompanyId || String(updatedCompanyId) === String(effectiveCompanyId)) {
        loadNavigationConfig();
      }
    };

    if (typeof window !== 'undefined') {
      window.addEventListener(WORKFLOWS_UPDATED_EVENT, handleWorkflowsUpdated);
    }

    return () => {
      isMounted = false;
      if (typeof window !== 'undefined') {
        window.removeEventListener(WORKFLOWS_UPDATED_EVENT, handleWorkflowsUpdated);
      }
    };
  }, [detectedModule, tabs, effectiveCompanyId]);

  const effectiveTabs = dynamicState?.tabs || tabs;
  const nextStepByTabKey = dynamicState?.nextStepByTabKey || {};
  const hiddenTabKeys = dynamicState?.hiddenTabKeys || [];
  const automationsByTabKey = dynamicState?.automationsByTabKey || {};

  const currentPath = (location.pathname || '').replace(/\/+$/, '').toLowerCase();
  const searchParams = useMemo(() => new URLSearchParams(location.search), [location.search]);
  const queryTab = searchParams.get('tab')?.toLowerCase();

  // Strip company prefix for clean normalized comparison: /company/[id]/path -> /path
  const stripCompanyPrefix = (p) => (p ? p.replace(/^\/company\/[^/]+/, '') : '');
  const cleanCurrentPath = stripCompanyPrefix(currentPath);

  // Gracefully redirect if user navigates directly to a workflow-skipped Sales step
  useEffect(() => {
    if (!dynamicState || onTabChange || detectedModule !== 'SALES' || hiddenTabKeys.length === 0 || effectiveTabs.length === 0) {
      return;
    }
    const hiddenSet = new Set(hiddenTabKeys);
    const matchingHiddenTab = tabs.find((item) => {
      if (!hiddenSet.has(item.key)) return false;
      const allPaths = [
        item.path,
        buildPath(item.path),
        stripCompanyPrefix(item.path),
        ...(item.aliases || []),
      ]
        .filter(Boolean)
        .map((p) => p.replace(/\/+$/, '').toLowerCase());
      return allPaths.some(
        (norm) =>
          currentPath === norm ||
          cleanCurrentPath === norm ||
          currentPath.startsWith(`${norm}/`) ||
          cleanCurrentPath.startsWith(`${norm}/`)
      );
    });

    if (matchingHiddenTab) {
      const fallbackTarget = effectiveTabs[0]?.path || '/accounts/transactions/quotations';
      navigate(buildPath(fallbackTarget), { replace: true });
    }
  }, [dynamicState, onTabChange, detectedModule, hiddenTabKeys, effectiveTabs, tabs, currentPath, cleanCurrentPath, buildPath, navigate]);

  // Compute the single best active tab key
  const activeItemKey = useMemo(() => {
    // 1. Explicit prop passed
    const explicit = activeKey || activeTab;
    if (explicit) {
      const match = effectiveTabs.find((t) => (t.key || t.label)?.toLowerCase() === explicit.toLowerCase());
      if (match) return match.key || match.label;
    }

    // 2. Query param matching (e.g. ?tab=reports)
    if (queryTab) {
      const match = effectiveTabs.find((t) => t.key?.toLowerCase() === queryTab || t.label?.toLowerCase() === queryTab);
      if (match) return match.key || match.label;
    }

    // 3. Path segment / route matching with specific scoring
    let bestKey = null;
    let highestScore = -1;

    effectiveTabs.forEach((item) => {
      const key = item.key || item.label;
      const targetPath = buildPath(item.path);
      const allPaths = [
        item.path,
        targetPath,
        stripCompanyPrefix(item.path),
        stripCompanyPrefix(targetPath),
        ...(item.aliases || []),
        ...(item.aliases ? item.aliases.map((a) => buildPath(a)) : []),
        ...(item.aliases ? item.aliases.map((a) => stripCompanyPrefix(a)) : [])
      ].filter(Boolean);

      allPaths.forEach((p) => {
        const norm = p.replace(/\/+$/, '').toLowerCase();
        if (!norm) return;

        // Exact match
        if (currentPath === norm || cleanCurrentPath === norm) {
          const score = 1000 + norm.length;
          if (score > highestScore) {
            highestScore = score;
            bestKey = key;
          }
        }
        // Sub-path match: currentPath starts with norm + '/'
        else if (currentPath.startsWith(`${norm}/`) || cleanCurrentPath.startsWith(`${norm}/`)) {
          const isGenericParent =
            norm === '/accounts/transactions/expenses' ||
            norm.endsWith('/transactions/expenses') ||
            norm === '/finance/expenses' ||
            norm.endsWith('/finance/expenses');
          const score = isGenericParent ? 10 : 200 + norm.length;
          if (score > highestScore) {
            highestScore = score;
            bestKey = key;
          }
        }
        // Tab key segment match
        else if (
          item.key &&
          (cleanCurrentPath.endsWith(`/${item.key.toLowerCase()}`) ||
            cleanCurrentPath.includes(`/${item.key.toLowerCase()}/`))
        ) {
          const score = 500 + item.key.length;
          if (score > highestScore) {
            highestScore = score;
            bestKey = key;
          }
        }
      });
    });

    // 4. Default fallback: if in sales module or on sales route, default to first tab (quotations)
    if (!bestKey && effectiveTabs.length > 0 && (detectedModule === 'SALES' || cleanCurrentPath.includes('sales') || cleanCurrentPath.includes('quotations'))) {
      return effectiveTabs[0].key || effectiveTabs[0].label;
    }

    // 5. Default fallback: if in expenses module but on base route, default to first tab (requests)
    if (!bestKey && effectiveTabs.length > 0 && cleanCurrentPath.includes('expenses')) {
      return effectiveTabs[0].key || effectiveTabs[0].label;
    }

    // 6. Default fallback: if in purchase module or on purchase route, default to first tab (requisitions)
    if (!bestKey && effectiveTabs.length > 0 && (detectedModule === 'PURCHASE' || cleanCurrentPath.includes('purchase') || cleanCurrentPath.includes('requisition') || cleanCurrentPath.includes('rfq'))) {
      return effectiveTabs[0].key || effectiveTabs[0].label;
    }

    return bestKey;
  }, [effectiveTabs, currentPath, cleanCurrentPath, queryTab, activeKey, activeTab, buildPath, detectedModule]);

  const primaryNextStepKey =
    detectedModule === 'SALES' && activeItemKey ? nextStepByTabKey[activeItemKey] || null : null;

  return (
    <div className="bg-[var(--color-surface-2)]/90 dark:bg-[#161922]/90 backdrop-blur-md border-b border-[var(--color-border)] dark:border-[#2A2F3D] px-3 sm:px-6 py-2 sm:py-2.5 overflow-x-auto hide-scrollbar touch-scroll shrink-0 shadow-[0_4px_20px_-10px_rgba(0,0,0,0.02)]">
      <div className="flex items-center gap-1 min-w-max">
        {effectiveTabs.map((item) => {
          const Icon = item.icon;
          const targetPath = buildPath(item.path);
          const itemKey = item.key || item.label;
          const isActive = itemKey === activeItemKey;
          const isNextStep = !isActive && itemKey === primaryNextStepKey;

          const tabClassName = `flex items-center gap-2 px-3 py-1.5 rounded-lg text-[10.4px] font-semibold whitespace-nowrap shrink-0 transition-all duration-200 ${isActive
              ? 'bg-[var(--color-primary)] text-white shadow-xs border border-[var(--color-primary)] dark:bg-[#4C8DFF] dark:text-white dark:border-[#4C8DFF]'
              : isNextStep
                ? 'text-[var(--color-primary)] bg-[var(--color-primary)]/5 hover:bg-[var(--color-primary)]/10 dark:text-[#7EB0FF] dark:bg-[#4C8DFF]/10 dark:hover:bg-[#4C8DFF]/20 border border-[var(--color-primary)]/20 dark:border-[#4C8DFF]/25'
                : 'text-[var(--color-text-secondary)] hover:text-[var(--color-text-primary)] hover:bg-[var(--color-sidebar-hover-bg)]/60 dark:text-[#A0A6B5] dark:hover:text-[#E6E8EE] dark:hover:bg-[#222736] border border-transparent'
            }`;

          const tabAutomation = automationsByTabKey[itemKey];
          const hasAutomation = Boolean(tabAutomation && tabAutomation.count > 0);
          const automationTooltip = hasAutomation
            ? `Active automation${tabAutomation.count > 1 ? 's' : ''}: ${tabAutomation.workflows.map((w) => w.name).join(', ')}`
            : undefined;
          const tabTitle = [
            isNextStep ? 'Primary next step in your company workflow' : null,
            automationTooltip,
          ]
            .filter(Boolean)
            .join(' • ') || undefined;

          const nextBadge = isNextStep ? (
            <span
              data-next-step="true"
              className="ml-0.5 px-1.5 py-0.5 rounded-full text-[9px] font-bold uppercase tracking-wider bg-[var(--color-primary)]/15 text-[var(--color-primary)] dark:bg-[#4C8DFF]/20 dark:text-[#9FC4FF]"
            >
              Next
            </span>
          ) : null;

          const automationBadge = hasAutomation ? (
            <span
              data-automation-count={tabAutomation.count}
              className={`inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded-full text-[9px] font-bold leading-none ${
                isActive
                  ? 'bg-white/20 text-white'
                  : 'bg-emerald-500/10 text-emerald-700 dark:bg-emerald-500/20 dark:text-emerald-300 border border-emerald-500/20'
              }`}
              title={automationTooltip}
            >
              <Zap size={9} className="shrink-0" />
              {tabAutomation.count}
            </span>
          ) : null;

          if (onTabChange) {
            return (
              <button
                key={itemKey}
                type="button"
                onClick={() => onTabChange(itemKey)}
                className={tabClassName}
                aria-current={isActive ? 'page' : undefined}
                title={tabTitle}
              >
                {Icon && <Icon size={14} className={isActive ? 'text-white' : 'text-zinc-400 dark:text-[#6B7184]'} />}
                {item.label}
                {automationBadge}
                {nextBadge}
              </button>
            );
          }

          return (
            <Link
              key={itemKey}
              to={targetPath}
              className={tabClassName}
              aria-current={isActive ? 'page' : undefined}
              title={tabTitle}
            >
              {Icon && <Icon size={14} className={isActive ? 'text-white' : 'text-zinc-400 dark:text-[#6B7184]'} />}
              {item.label}
              {automationBadge}
              {nextBadge}
            </Link>
          );
        })}
      </div>
    </div>
  );
}
