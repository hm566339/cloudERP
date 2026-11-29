package com.erp.workflow.automation.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a workflow or execution exceeds configured enterprise quotas
 * (e.g., node count, payload size, graph size, or concurrent tenant executions).
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class AutomationQuotaExceededException extends RuntimeException {

    public AutomationQuotaExceededException(String message) {
        super(message);
    }

    public AutomationQuotaExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}
