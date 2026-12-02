package com.erp.workflow.automation.security;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.security.SecurityUtils;
import com.erp.workflow.security.authorization.AuthenticatedUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enterprise Governance & Security Service for Automation Engine.
 * Enforces:
 * 1. Role-Based Access Control (RBAC): view, edit, publish, execute, administer.
 * 2. Tenant isolation at all request and service boundaries.
 * 3. Workflow graph quotas: max 100 nodes, max 1MB graph JSON size.
 * 4. Payload size limits: max 5MB payload size.
 * 5. Execution concurrency limits: max 10 concurrent active runs per tenant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationSecurityService {

    public static final int MAX_NODE_COUNT = 100;
    public static final int MAX_GRAPH_JSON_BYTES = 1_048_576; // 1 MB
    public static final int MAX_PAYLOAD_BYTES = 5_242_880;     // 5 MB
    public static final int MAX_CONCURRENT_EXECUTIONS_PER_TENANT = 10;
    public static final int DEFAULT_NODE_TIMEOUT_SECONDS = 60;
    public static final int DEFAULT_WORKFLOW_TIMEOUT_SECONDS = 300;

    private final AutomationExecutionRepository executionRepository;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // Tenant Isolation
    // =========================================================================

    /**
     * Enforces that the caller has authorization to act on the target company.
     * Fails closed if the caller's company does not match and caller is not SYSTEM_ADMIN.
     */
    public void enforceTenantAccess(UUID targetCompanyId) {
        if (targetCompanyId == null) {
            throw new UnauthorizedWorkflowActionException("Tenant company context is required");
        }

        if (SecurityUtils.isSystemAdmin()) {
            return; // System admin has cross-tenant access
        }

        Optional<UUID> userCompanyIdOpt = SecurityUtils.getCurrentCompanyId();
        if (userCompanyIdOpt.isEmpty()) {
            throw new UnauthorizedWorkflowActionException("Authenticated tenant context is missing");
        }

        UUID userCompanyId = userCompanyIdOpt.get();
        if (!userCompanyId.equals(targetCompanyId)) {
            log.warn("Cross-tenant access attempted! Caller company={} target={}", userCompanyId, targetCompanyId);
            throw new AccessDeniedException("Tenant isolation violation: Access denied to target company resources");
        }
    }

    // =========================================================================
    // RBAC Permission Checks
    // =========================================================================

    public void checkCanRead(UUID companyId) {
        enforceTenantAccess(companyId);
        if (SecurityUtils.isSystemAdmin()) return;
        if (!hasAnyPermission("WORKFLOW_DEFINITIONS:READ", "WORKFLOW:READ", "WORKFLOW_TASKS:READ", "ROLE_ADMIN", "ROLE_OWNER", "ROLE_USER")) {
            throw new AccessDeniedException("Insufficient permissions: WORKFLOW_DEFINITIONS:READ required");
        }
    }

    public void checkCanWrite(UUID companyId) {
        enforceTenantAccess(companyId);
        if (SecurityUtils.isSystemAdmin()) return;
        if (!hasAnyPermission("WORKFLOW_DEFINITIONS:WRITE", "WORKFLOW_DEFINITIONS:CREATE", "WORKFLOW_DEFINITIONS:UPDATE", "WORKFLOW:WRITE", "ROLE_ADMIN", "ROLE_OWNER", "ROLE_MANAGER")) {
            throw new AccessDeniedException("Insufficient permissions: WORKFLOW_DEFINITIONS:WRITE required");
        }
    }

    public void checkCanPublish(UUID companyId) {
        enforceTenantAccess(companyId);
        if (SecurityUtils.isSystemAdmin()) return;
        if (!hasAnyPermission("WORKFLOW_DEFINITIONS:PUBLISH", "WORKFLOW_DEFINITIONS:ACTIVATE", "WORKFLOW_DEFINITIONS:WRITE", "WORKFLOW:WRITE", "WORKFLOW:ACTIVATE", "ROLE_ADMIN", "ROLE_OWNER")) {
            throw new AccessDeniedException("Insufficient permissions: WORKFLOW_DEFINITIONS:PUBLISH required");
        }
    }

    public void checkCanExecute(UUID companyId) {
        enforceTenantAccess(companyId);
        if (SecurityUtils.isSystemAdmin()) return;
        if (!hasAnyPermission("WORKFLOW_DEFINITIONS:EXECUTE", "WORKFLOW_DEFINITIONS:READ", "WORKFLOW:READ", "WORKFLOW:EXECUTE", "WORKFLOW_TASKS:WRITE", "ROLE_ADMIN", "ROLE_OWNER", "ROLE_MANAGER", "ROLE_USER")) {
            throw new AccessDeniedException("Insufficient permissions: WORKFLOW_DEFINITIONS:EXECUTE required");
        }
    }

    public void checkCanAdminister(UUID companyId) {
        enforceTenantAccess(companyId);
        if (SecurityUtils.isSystemAdmin()) return;
        if (!hasAnyPermission("WORKFLOW_DEFINITIONS:ADMIN", "WORKFLOW:ADMIN", "ROLE_ADMIN", "ROLE_OWNER")) {
            throw new AccessDeniedException("Insufficient permissions: WORKFLOW_DEFINITIONS:ADMIN required");
        }
    }

    private boolean hasAnyPermission(String... permissions) {
        Optional<AuthenticatedUser> authUserOpt = SecurityUtils.getAuthenticatedUser();
        List<String> roles = SecurityUtils.getCurrentRoles();

        for (String perm : permissions) {
            if (perm.startsWith("ROLE_")) {
                String clean = perm.substring(5);
                if (SecurityUtils.hasRole(clean)) return true;
                if (roles.stream().anyMatch(r -> r.equalsIgnoreCase(perm) || r.equalsIgnoreCase(clean))) return true;
            } else {
                if (authUserOpt.isPresent()) {
                    String[] parts = perm.split(":");
                    if (parts.length == 2 && authUserOpt.get().hasPermission(parts[0], parts[1])) {
                        return true;
                    }
                }
                if (roles.contains(perm)) return true;
            }
        }
        return false;
    }

    // =========================================================================
    // Quota Enforcement
    // =========================================================================

    /**
     * Validates graph size in bytes and node count.
     */
    public void validateGraphQuotas(String graphJson) {
        if (!StringUtils.hasText(graphJson)) {
            return;
        }

        byte[] bytes = graphJson.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_GRAPH_JSON_BYTES) {
            throw new AutomationQuotaExceededException(
                    "Workflow graph size (" + (bytes.length / 1024) + " KB) exceeds maximum allowed quota of " +
                    (MAX_GRAPH_JSON_BYTES / 1024) + " KB."
            );
        }

        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodesNode = root.get("nodes");
            if (nodesNode != null && nodesNode.isArray()) {
                int nodeCount = nodesNode.size();
                if (nodeCount > MAX_NODE_COUNT) {
                    throw new AutomationQuotaExceededException(
                            "Workflow node count (" + nodeCount + ") exceeds maximum allowed quota of " +
                            MAX_NODE_COUNT + " nodes per workflow."
                    );
                }
            }
        } catch (AutomationQuotaExceededException ex) {
            throw ex;
        } catch (Exception ex) {
            log.debug("Skipping node count quota check on non-JSON graph format: {}", ex.getMessage());
        }
    }

    /**
     * Validates trigger or step payload size in bytes.
     */
    public void validatePayloadQuota(String payloadJson) {
        if (!StringUtils.hasText(payloadJson)) {
            return;
        }

        byte[] bytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_PAYLOAD_BYTES) {
            throw new AutomationQuotaExceededException(
                    "Payload size (" + (bytes.length / 1024 / 1024) + " MB) exceeds maximum allowed quota of " +
                    (MAX_PAYLOAD_BYTES / 1024 / 1024) + " MB."
            );
        }
    }

    /**
     * Checks if tenant has reached concurrent execution limits.
     */
    public void validateExecutionConcurrency(UUID companyId) {
        if (companyId == null) return;

        long activeCount = executionRepository.searchExecutions(
                companyId,
                null,
                AutomationExecutionStatus.RUNNING,
                PageRequest.of(0, 100)
        ).getTotalElements();

        if (activeCount >= MAX_CONCURRENT_EXECUTIONS_PER_TENANT) {
            throw new AutomationQuotaExceededException(
                    "Tenant concurrency limit reached: " + activeCount + " active runs currently executing. " +
                    "Maximum permitted concurrent runs is " + MAX_CONCURRENT_EXECUTIONS_PER_TENANT + "."
            );
        }
    }
}
