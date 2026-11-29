package com.erp.workflow.automation.service;

import com.erp.workflow.automation.enums.AutomationAuditEventType;

import java.util.UUID;

public interface AutomationAuditService {

    void recordEvent(
            UUID companyId,
            UUID workflowId,
            UUID executionId,
            AutomationAuditEventType eventType,
            UUID userId,
            String username,
            String actionSummary,
            String details,
            String ipAddress
    );
}
