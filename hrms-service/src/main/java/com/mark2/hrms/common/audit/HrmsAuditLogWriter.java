package com.mark2.hrms.common.audit;

import com.mark2.hrms.integration.entity.HrmsAuditLog;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class HrmsAuditLogWriter {

    private final EntityManager entityManager;

    public void record(UUID companyId, UUID actorUserId, String moduleName, String entityName,
                       UUID entityId, String actionType, JsonNode oldValue, JsonNode newValue, String ipAddress) {
        HrmsAuditLog log = HrmsAuditLog.builder()
                .companyId(companyId)
                .actorUserId(actorUserId)
                .moduleName(moduleName)
                .entityName(entityName)
                .entityId(entityId)
                .actionType(actionType)
                .oldValue(oldValue)
                .newValue(newValue)
                .ipAddress(ipAddress)
                .build();
        entityManager.persist(log);
    }
}
