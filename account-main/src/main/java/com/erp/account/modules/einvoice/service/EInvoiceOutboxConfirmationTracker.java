package com.erp.account.modules.einvoice.service;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks RabbitMQ mandatory ReturnsCallback events by correlation ID so an ACKed
 * yet unroutable message is never treated as PUBLISHED.
 */
@Component
public class EInvoiceOutboxConfirmationTracker {

    public static final String CORRELATION_HEADER = "x-outbox-correlation-id";

    private final Map<String, String> returnedReasons = new ConcurrentHashMap<>();

    public void markReturned(String correlationId, String reason) {
        if (StringUtils.hasText(correlationId)) {
            returnedReasons.put(correlationId, StringUtils.hasText(reason) ? reason : "Message returned by broker");
        }
    }

    public String consumeReturnReason(String correlationId) {
        if (!StringUtils.hasText(correlationId)) {
            return null;
        }
        return returnedReasons.remove(correlationId);
    }

    public void clear(String correlationId) {
        if (StringUtils.hasText(correlationId)) {
            returnedReasons.remove(correlationId);
        }
    }
}
