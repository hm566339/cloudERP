import { useEffect, useState } from 'react';
import automationApi from '../../automation-builder/api/automationApi';
import { resolveTabAutomations } from '../../../components/module-tabs/tabAutomationResolver';

function extractWorkflowList(res) {
  if (Array.isArray(res)) return res;
  if (Array.isArray(res?.content)) return res.content;
  if (Array.isArray(res?.data?.content)) return res.data.content;
  if (Array.isArray(res?.data)) return res.data;
  return [];
}

/**
 * Loads active company automation workflows (workflows?status=ACTIVE&size=200)
 * and maps them by HR tab key using resolveTabAutomations.
 */
export default function useHrTabWorkflows(companyId) {
  const [automationsByTabKey, setAutomationsByTabKey] = useState({});

  useEffect(() => {
    let mounted = true;
    automationApi
      .getWorkflows({
        status: 'ACTIVE',
        size: 200,
        companyId: companyId || undefined,
      })
      .then((res) => {
        if (!mounted) return;
        const list = extractWorkflowList(res);
        setAutomationsByTabKey(resolveTabAutomations(list));
      })
      .catch(() => {
        if (mounted) setAutomationsByTabKey({});
      });
    return () => {
      mounted = false;
    };
  }, [companyId]);

  return automationsByTabKey;
}
