package com.erp.account.modules.einvoice.service;

import com.erp.account.modules.einvoice.dto.EInvoiceQueueMessage;
import com.erp.account.modules.einvoice.entity.EInvoiceOutbox;
import com.erp.account.modules.einvoice.repository.EInvoiceOutboxRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class EInvoiceOutboxPublisher {

    public static final int MAX_OUTBOX_RETRIES = 5;
    private static final long LEASE_SECONDS = 60L;
    private static final long DEFAULT_CONFIRM_TIMEOUT_MS = 5000L;

    private final EInvoiceOutboxRepository outboxRepository;
    private final RabbitTemplate einvoiceRabbitTemplate;
    private final ObjectMapper objectMapper;
    private final EInvoiceOutboxConfirmationTracker confirmationTracker;
    private final TransactionTemplate transactionTemplate;
    private final long confirmTimeoutMs;

    @Autowired
    public EInvoiceOutboxPublisher(
            EInvoiceOutboxRepository outboxRepository,
            RabbitTemplate einvoiceRabbitTemplate,
            ObjectMapper objectMapper,
            @Autowired(required = false) EInvoiceOutboxConfirmationTracker confirmationTracker,
            @Autowired(required = false) TransactionTemplate transactionTemplate) {
        this(outboxRepository, einvoiceRabbitTemplate, objectMapper,
                confirmationTracker != null ? confirmationTracker : new EInvoiceOutboxConfirmationTracker(),
                transactionTemplate, DEFAULT_CONFIRM_TIMEOUT_MS);
    }

    public EInvoiceOutboxPublisher(
            EInvoiceOutboxRepository outboxRepository,
            RabbitTemplate einvoiceRabbitTemplate,
            ObjectMapper objectMapper,
            EInvoiceOutboxConfirmationTracker confirmationTracker,
            TransactionTemplate transactionTemplate,
            long confirmTimeoutMs) {
        this.outboxRepository = outboxRepository;
        this.einvoiceRabbitTemplate = einvoiceRabbitTemplate;
        this.objectMapper = objectMapper;
        this.confirmationTracker = confirmationTracker;
        this.transactionTemplate = transactionTemplate;
        this.confirmTimeoutMs = confirmTimeoutMs > 0 ? confirmTimeoutMs : DEFAULT_CONFIRM_TIMEOUT_MS;
    }

    /**
     * Immediate two-phase dispatch after job creation transaction commits.
     * Never holds a database transaction open while awaiting RabbitMQ broker confirmation.
     */
    public void publishImmediately(EInvoiceOutbox outbox, EInvoiceQueueMessage message) {
        if (outbox == null || outbox.getId() == null) {
            return;
        }
        String correlationId = claimForPublish(outbox.getId(), outbox);
        if (correlationId == null) {
            return;
        }
        PublishOutcome outcome = sendAndAwaitConfirm(outbox.getExchange(), outbox.getRoutingKey(), message, correlationId);
        finalizePublish(outbox.getId(), outbox, correlationId, outcome);
    }

    /**
     * Scheduled sweeper claims PENDING rows and expired PUBLISHING leases in short DB transactions,
     * awaits broker confirmation outside any DB transaction, and updates status only on verified ACK.
     */
    @Scheduled(fixedDelay = 15000)
    public void processPendingOutbox() {
        List<UUID> claimableIds = runInTx(() ->
                outboxRepository.findClaimableOutboxIds(LocalDateTime.now(), PageRequest.of(0, 50)));
        if (claimableIds == null || claimableIds.isEmpty()) {
            return;
        }

        for (UUID outboxId : claimableIds) {
            ClaimedOutbox claimed = runInTx(() -> claimOutboxEntity(outboxId));
            if (claimed == null) {
                continue;
            }
            PublishOutcome outcome;
            try {
                EInvoiceQueueMessage msg = objectMapper.readValue(claimed.payload(), EInvoiceQueueMessage.class);
                outcome = sendAndAwaitConfirm(claimed.exchange(), claimed.routingKey(), msg, claimed.correlationId());
            } catch (Exception e) {
                outcome = PublishOutcome.failure("Outbox payload deserialization failed: " + e.getMessage());
            }
            final PublishOutcome finalOutcome = outcome;
            runInTxWithoutResult(() -> applyOutcome(outboxId, claimed.correlationId(), finalOutcome));
        }
    }

    private String claimForPublish(UUID outboxId, EInvoiceOutbox fallback) {
        return runInTx(() -> {
            Optional<EInvoiceOutbox> lockedOpt = findForUpdate(outboxId);
            EInvoiceOutbox target = lockedOpt.orElse(fallback);
            if (!isClaimable(target, LocalDateTime.now())) {
                return null;
            }
            if (target.getRetryCount() >= MAX_OUTBOX_RETRIES) {
                target.setStatus("FAILED");
                target.setLeaseExpiresAt(null);
                target.setErrorMessage("Max outbox publish retries (" + MAX_OUTBOX_RETRIES + ") exceeded");
                outboxRepository.save(target);
                return null;
            }
            String correlationId = newCorrelationId(outboxId);
            target.setStatus("PUBLISHING");
            target.setCorrelationId(correlationId);
            target.setLeaseExpiresAt(LocalDateTime.now().plusSeconds(LEASE_SECONDS));
            outboxRepository.save(target);
            return correlationId;
        });
    }

    private ClaimedOutbox claimOutboxEntity(UUID outboxId) {
        Optional<EInvoiceOutbox> opt = findForUpdate(outboxId);
        if (opt.isEmpty()) {
            return null;
        }
        EInvoiceOutbox outbox = opt.get();
        if (!isClaimable(outbox, LocalDateTime.now())) {
            return null;
        }
        if (outbox.getRetryCount() >= MAX_OUTBOX_RETRIES) {
            outbox.setStatus("FAILED");
            outbox.setLeaseExpiresAt(null);
            outbox.setErrorMessage("Max outbox publish retries (" + MAX_OUTBOX_RETRIES + ") exceeded");
            outboxRepository.save(outbox);
            return null;
        }
        String correlationId = newCorrelationId(outboxId);
        outbox.setStatus("PUBLISHING");
        outbox.setCorrelationId(correlationId);
        outbox.setLeaseExpiresAt(LocalDateTime.now().plusSeconds(LEASE_SECONDS));
        outboxRepository.save(outbox);
        return new ClaimedOutbox(outbox.getExchange(), outbox.getRoutingKey(), outbox.getPayload(), correlationId);
    }

    private void finalizePublish(UUID outboxId, EInvoiceOutbox fallback, String correlationId, PublishOutcome outcome) {
        runInTxWithoutResult(() -> {
            Optional<EInvoiceOutbox> lockedOpt = findForUpdate(outboxId);
            EInvoiceOutbox target = lockedOpt.orElse(fallback);
            applyOutcomeToEntity(target, correlationId, outcome);
        });
    }

    private void applyOutcome(UUID outboxId, String correlationId, PublishOutcome outcome) {
        findForUpdate(outboxId).ifPresent(target -> applyOutcomeToEntity(target, correlationId, outcome));
    }

    private void applyOutcomeToEntity(EInvoiceOutbox target, String correlationId, PublishOutcome outcome) {
        if (target.getCorrelationId() != null && !target.getCorrelationId().equals(correlationId)) {
            log.warn("Ignoring stale outbox publish outcome for id={} correlationId={}", target.getId(), correlationId);
            return;
        }
        target.setLeaseExpiresAt(null);
        if (outcome.confirmed()) {
            target.setStatus("PUBLISHED");
            target.setPublishedAt(LocalDateTime.now());
            target.setErrorMessage(null);
            log.info("e-Invoice job {} outbox {} confirmed PUBLISHED | correlationId={}",
                    target.getJobId(), target.getId(), correlationId);
        } else {
            int nextRetries = (target.getRetryCount() != null ? target.getRetryCount() : 0) + 1;
            target.setRetryCount(nextRetries);
            target.setStatus(nextRetries >= MAX_OUTBOX_RETRIES ? "FAILED" : "PENDING");
            target.setErrorMessage(PayloadSanitizer.sanitize(outcome.errorMessage()));
            log.warn("e-Invoice job {} outbox {} NOT confirmed ({}) | nextStatus={} retries={}",
                    target.getJobId(), target.getId(), target.getErrorMessage(), target.getStatus(), nextRetries);
        }
        outboxRepository.save(target);
    }

    private PublishOutcome sendAndAwaitConfirm(String exchange, String routingKey, EInvoiceQueueMessage message, String correlationId) {
        CorrelationData correlationData = new CorrelationData(correlationId);
        MessagePostProcessor postProcessor = amqpMessage -> {
            amqpMessage.getMessageProperties().setHeader(EInvoiceOutboxConfirmationTracker.CORRELATION_HEADER, correlationId);
            return amqpMessage;
        };
        try {
            einvoiceRabbitTemplate.convertAndSend(exchange, routingKey, message, postProcessor, correlationData);
            CorrelationData.Confirm confirm = correlationData.getFuture().get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
            String returnedReason = confirmationTracker.consumeReturnReason(correlationId);
            if (correlationData.getReturned() != null && !StringUtils.hasText(returnedReason)) {
                returnedReason = "Unroutable message returned: code=" + correlationData.getReturned().getReplyCode()
                        + " reason=" + correlationData.getReturned().getReplyText();
            }
            if (StringUtils.hasText(returnedReason)) {
                return PublishOutcome.failure(returnedReason);
            }
            if (confirm == null || !confirm.isAck()) {
                String cause = confirm != null && StringUtils.hasText(confirm.getReason())
                        ? confirm.getReason()
                        : "Broker NACK without reason";
                return PublishOutcome.failure("RabbitMQ publisher NACK: " + cause);
            }
            return PublishOutcome.success();
        } catch (Exception e) {
            confirmationTracker.clear(correlationId);
            return PublishOutcome.failure("RabbitMQ publisher confirmation failed: " + e.getMessage());
        }
    }

    private Optional<EInvoiceOutbox> findForUpdate(UUID id) {
        Optional<EInvoiceOutbox> locked = outboxRepository.findWithLockById(id);
        if (locked != null && locked.isPresent()) {
            return locked;
        }
        return outboxRepository.findById(id);
    }

    private boolean isClaimable(EInvoiceOutbox outbox, LocalDateTime now) {
        if (outbox == null) {
            return false;
        }
        if ("PENDING".equals(outbox.getStatus())) {
            return true;
        }
        return "PUBLISHING".equals(outbox.getStatus())
                && outbox.getLeaseExpiresAt() != null
                && outbox.getLeaseExpiresAt().isBefore(now);
    }

    private String newCorrelationId(UUID outboxId) {
        return outboxId.toString().substring(0, 8) + ":" + UUID.randomUUID().toString().substring(0, 12);
    }

    private <T> T runInTx(java.util.function.Supplier<T> action) {
        if (transactionTemplate != null) {
            return transactionTemplate.execute(status -> action.get());
        }
        return action.get();
    }

    private void runInTxWithoutResult(Runnable action) {
        if (transactionTemplate != null) {
            transactionTemplate.executeWithoutResult(status -> action.run());
        } else {
            action.run();
        }
    }

    private record ClaimedOutbox(String exchange, String routingKey, String payload, String correlationId) {}

    private record PublishOutcome(boolean confirmed, String errorMessage) {
        static PublishOutcome success() {
            return new PublishOutcome(true, null);
        }

        static PublishOutcome failure(String errorMessage) {
            return new PublishOutcome(false, errorMessage);
        }
    }
}
