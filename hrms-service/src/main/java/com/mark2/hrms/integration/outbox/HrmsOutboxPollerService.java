package com.mark2.hrms.integration.outbox;

import com.mark2.hrms.common.enums.OutboxStatus;
import com.mark2.hrms.integration.entity.HrmsOutboxEvent;
import com.mark2.hrms.integration.notification.HrNotificationService;
import com.mark2.hrms.integration.repository.HrmsOutboxEventRepository;
import com.mark2.hrms.payroll.service.PayrollAccountingOrchestrator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class HrmsOutboxPollerService {

    public static final String EVENT_PAYROLL_ACCOUNTING_POST = "PAYROLL_ACCOUNTING_POST";
    public static final String EVENT_HR_NOTIFICATION_EMAIL = "HR_NOTIFICATION_EMAIL";
    public static final String EVENT_HR_NOTIFICATION_CHAT = "HR_NOTIFICATION_CHAT";
    public static final String EVENT_HR_AUTOMATION_DOMAIN_EVENT = "HR_AUTOMATION_DOMAIN_EVENT";

    private final HrmsOutboxEventRepository outboxEventRepository;
    private final PayrollAccountingOrchestrator accountingOrchestrator;
    private final HrNotificationService hrNotificationService;

    public HrmsOutboxPollerService(
            HrmsOutboxEventRepository outboxEventRepository,
            @Lazy PayrollAccountingOrchestrator accountingOrchestrator,
            @Lazy HrNotificationService hrNotificationService) {
        this.outboxEventRepository = outboxEventRepository;
        this.accountingOrchestrator = accountingOrchestrator;
        this.hrNotificationService = hrNotificationService;
    }

    @Value("${erp.hr.outbox.batch-size:25}")
    private int batchSize;

    @Value("${erp.hr.outbox.max-retries:5}")
    private int maxRetries;

    @Transactional
    public HrmsOutboxEvent enqueueEvent(UUID companyId, String aggregateType, UUID aggregateId,
                                         String eventType, String idempotencyKey,
                                         String correlationId, JsonNode payload) {
        return outboxEventRepository.findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)
                .orElseGet(() -> outboxEventRepository.save(HrmsOutboxEvent.builder()
                        .companyId(companyId)
                        .aggregateType(aggregateType)
                        .aggregateId(aggregateId)
                        .eventType(eventType)
                        .eventVersion(1)
                        .partitionKey(aggregateId.toString())
                        .idempotencyKey(idempotencyKey)
                        .correlationId(correlationId)
                        .payload(payload)
                        .status(OutboxStatus.PENDING)
                        .retryCount(0)
                        .build()));
    }

    @Scheduled(fixedDelayString = "${erp.hr.outbox.poll-delay-ms:15000}")
    @Transactional
    public void pollAndDispatch() {
        List<HrmsOutboxEvent> events = outboxEventRepository.claimPendingEvents(batchSize);
        if (events.isEmpty()) {
            return;
        }
        for (HrmsOutboxEvent event : events) {
            processEvent(event);
        }
    }

    public void processEvent(HrmsOutboxEvent event) {
        event.setStatus(OutboxStatus.PROCESSING);
        outboxEventRepository.save(event);

        try {
            if (EVENT_PAYROLL_ACCOUNTING_POST.equals(event.getEventType())) {
                accountingOrchestrator.dispatchPosting(event.getAggregateId(), event.getCompanyId());
            } else if (EVENT_HR_NOTIFICATION_EMAIL.equals(event.getEventType())
                    || EVENT_HR_NOTIFICATION_CHAT.equals(event.getEventType())
                    || EVENT_HR_AUTOMATION_DOMAIN_EVENT.equals(event.getEventType())) {
                hrNotificationService.dispatchOutboxEvent(event);
            } else {
                log.debug("No handler registered for outbox eventType={}; marking processed", event.getEventType());
            }
            event.setStatus(OutboxStatus.PROCESSED);
            event.setProcessedAt(OffsetDateTime.now());
            event.setErrorMessage(null);
            outboxEventRepository.save(event);
        } catch (Exception ex) {
            int nextRetry = event.getRetryCount() + 1;
            event.setRetryCount(nextRetry);
            event.setErrorMessage(ex.getMessage());
            if (nextRetry >= maxRetries) {
                event.setStatus(OutboxStatus.DEAD_LETTER);
                log.error("Outbox event {} moved to DEAD_LETTER after {} retries: {}",
                        event.getId(), nextRetry, ex.getMessage());
            } else {
                event.setStatus(OutboxStatus.FAILED);
                long backoffSeconds = (long) Math.pow(2, Math.min(nextRetry, 6)) * 30L;
                event.setNextRetryAt(OffsetDateTime.now().plusSeconds(backoffSeconds));
                log.warn("Outbox event {} failed (attempt {}); scheduled retry at {}",
                        event.getId(), nextRetry, event.getNextRetryAt());
            }
            outboxEventRepository.save(event);
        }
    }
}
