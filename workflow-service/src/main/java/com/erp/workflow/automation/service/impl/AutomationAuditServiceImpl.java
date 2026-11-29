package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.entity.AutomationAuditEvent;
import com.erp.workflow.automation.enums.AutomationAuditEventType;
import com.erp.workflow.automation.repository.AutomationAuditEventRepository;
import com.erp.workflow.automation.service.AutomationAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationAuditServiceImpl implements AutomationAuditService {

    private final AutomationAuditEventRepository auditRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordEvent(
            UUID companyId,
            UUID workflowId,
            UUID executionId,
            AutomationAuditEventType eventType,
            UUID userId,
            String username,
            String actionSummary,
            String details,
            String ipAddress) {
        try {
            AutomationAuditEvent event = AutomationAuditEvent.builder()
                    .companyId(companyId)
                    .workflowId(workflowId)
                    .executionId(executionId)
                    .eventType(eventType)
                    .performedBy(userId != null ? userId : UUID.fromString("00000000-0000-0000-0000-000000000000"))
                    .performedByUsername(username != null ? username : "system")
                    .actionSummary(actionSummary)
                    .details(details)
                    .ipAddress(ipAddress)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditRepository.save(event);
        } catch (Exception ex) {
            log.error("Failed to record automation audit event: companyId={}, type={}, summary={}", companyId, eventType, actionSummary, ex);
        }
    }
}
