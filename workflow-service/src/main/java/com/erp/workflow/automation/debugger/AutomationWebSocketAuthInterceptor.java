package com.erp.workflow.automation.debugger;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Server-side authorization validator for WebSocket / STOMP automation debugger topics.
 * Validates subscriptions against authenticated user company context.
 * Never trusts client-supplied tenant headers or mismatched path destinations.
 */
@Component
@Slf4j
public class AutomationWebSocketAuthInterceptor {

    private static final Pattern EXECUTION_TOPIC_PATTERN =
            Pattern.compile("^/topic/company\\.([a-fA-F0-9\\-]+)\\.automation\\.executions\\.([a-fA-F0-9\\-]+)$");

    private static final Pattern WORKFLOW_TOPIC_PATTERN =
            Pattern.compile("^/topic/company\\.([a-fA-F0-9\\-]+)\\.automation\\.workflows\\.([a-fA-F0-9\\-]+)$");

    /**
     * Authorizes a client subscription to an automation STOMP topic.
     *
     * @param destination STOMP topic destination string
     * @param userCompanyId Authenticated tenant company ID from server security context (never from client request)
     * @param isSystemAdmin Whether the authenticated user has SYSTEM_ADMIN role
     * @throws AccessDeniedException if destination attempts cross-tenant subscription or is malformed
     */
    public void authorizeSubscription(String destination, UUID userCompanyId, boolean isSystemAdmin) {
        if (destination == null || destination.isBlank()) {
            return;
        }

        // Only enforce for automation topic patterns
        Matcher execMatcher = EXECUTION_TOPIC_PATTERN.matcher(destination);
        if (execMatcher.matches()) {
            validateTenantAccess(execMatcher.group(1), userCompanyId, isSystemAdmin, destination);
            return;
        }

        Matcher wfMatcher = WORKFLOW_TOPIC_PATTERN.matcher(destination);
        if (wfMatcher.matches()) {
            validateTenantAccess(wfMatcher.group(1), userCompanyId, isSystemAdmin, destination);
        }
    }

    private void validateTenantAccess(String targetCompanyIdStr, UUID userCompanyId, boolean isSystemAdmin, String destination) {
        UUID targetCompanyId;
        try {
            targetCompanyId = UUID.fromString(targetCompanyIdStr);
        } catch (IllegalArgumentException e) {
            log.warn("Malformed UUID in STOMP destination: {}", destination);
            throw new AccessDeniedException("Invalid destination format");
        }

        if (isSystemAdmin) {
            // SYSTEM_ADMIN is authorized across tenants
            return;
        }

        if (userCompanyId == null || !userCompanyId.equals(targetCompanyId)) {
            log.warn("STOMP cross-tenant subscription BLOCKED! userCompanyId={} attempted destination={}",
                    userCompanyId, destination);
            throw new AccessDeniedException("Tenant isolation violation: cannot subscribe to another company's execution stream");
        }
    }
}
