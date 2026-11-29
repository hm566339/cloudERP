package com.erp.workflow.automation.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an HTTP connector or webhook URL violates Server-Side Request Forgery (SSRF) policy.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class SsrfProtectionException extends RuntimeException {

    public SsrfProtectionException(String message) {
        super(message);
    }

    public SsrfProtectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
