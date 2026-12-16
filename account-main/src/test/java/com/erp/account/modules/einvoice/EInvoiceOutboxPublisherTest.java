package com.erp.account.modules.einvoice;

import com.erp.account.modules.einvoice.dto.EInvoiceQueueMessage;
import com.erp.account.modules.einvoice.entity.EInvoiceOutbox;
import com.erp.account.modules.einvoice.repository.EInvoiceOutboxRepository;
import com.erp.account.modules.einvoice.service.EInvoiceOutboxConfirmationTracker;
import com.erp.account.modules.einvoice.service.EInvoiceOutboxPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EInvoiceOutboxPublisherTest {

    @Mock
    private EInvoiceOutboxRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private ObjectMapper objectMapper;
    private EInvoiceOutboxConfirmationTracker tracker;
    private EInvoiceOutboxPublisher publisher;

    private UUID outboxId;
    private UUID jobId;
    private UUID companyId;
    private UUID invoiceId;
    private EInvoiceQueueMessage queueMessage;
    private EInvoiceOutbox outbox;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        tracker = new EInvoiceOutboxConfirmationTracker();
        publisher = new EInvoiceOutboxPublisher(outboxRepository, rabbitTemplate, objectMapper, tracker, null, 200L);

        outboxId = UUID.randomUUID();
        jobId = UUID.randomUUID();
        companyId = UUID.randomUUID();
        invoiceId = UUID.randomUUID();
        queueMessage = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(UUID.randomUUID())
                .environment("SANDBOX")
                .build();
        outbox = EInvoiceOutbox.builder()
                .id(outboxId)
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .exchange("erp.einvoice.exchange")
                .routingKey("einvoice.generate")
                .payload(objectMapper.writeValueAsString(queueMessage))
                .status("PENDING")
                .retryCount(0)
                .build();
    }

    @Test
    @DisplayName("1. Successful broker ACK with no return transitions outbox to PUBLISHED")
    void testPublish_AckWithoutReturn_MarksPublished() {
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq("erp.einvoice.exchange"), eq("einvoice.generate"),
                any(EInvoiceQueueMessage.class), any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publishImmediately(outbox, queueMessage);

        assertEquals("PUBLISHED", outbox.getStatus());
        assertNotNull(outbox.getPublishedAt());
        assertNull(outbox.getLeaseExpiresAt());
        assertNull(outbox.getErrorMessage());
    }

    @Test
    @DisplayName("2. Broker NACK does NOT mark PUBLISHED; reverts to PENDING and increments retryCount")
    void testPublish_BrokerNack_RevertsToPending() {
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(false, "broker-nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publishImmediately(outbox, queueMessage);

        assertEquals("PENDING", outbox.getStatus());
        assertEquals(1, outbox.getRetryCount());
        assertNull(outbox.getPublishedAt());
        assertTrue(outbox.getErrorMessage().contains("NACK"));
    }

    @Test
    @DisplayName("3. Mandatory returned/unroutable message with ACK does NOT mark PUBLISHED")
    void testPublish_MandatoryReturnWithAck_RevertsToPending() {
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            tracker.markReturned(cd.getId(), "Unroutable message returned: code=312 NO_ROUTE");
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publishImmediately(outbox, queueMessage);

        assertEquals("PENDING", outbox.getStatus());
        assertEquals(1, outbox.getRetryCount());
        assertNull(outbox.getPublishedAt());
        assertTrue(outbox.getErrorMessage().contains("NO_ROUTE"));
    }

    @Test
    @DisplayName("4. Confirmation timeout does NOT mark PUBLISHED and sanitizes error")
    void testPublish_ConfirmTimeout_RevertsToPending() {
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));
        // Do not complete cd.getFuture() -> triggers 200ms timeout

        publisher.publishImmediately(outbox, queueMessage);

        assertEquals("PENDING", outbox.getStatus());
        assertEquals(1, outbox.getRetryCount());
        assertNull(outbox.getPublishedAt());
        assertTrue(outbox.getErrorMessage().contains("confirmation failed"));
    }

    @Test
    @DisplayName("5. Stale PUBLISHING lease (after crash) is recovered by sweeper; active lease is skipped")
    void testSweeper_RecoversStaleLease_SkipsActiveLease() {
        // Active lease -> skipped
        outbox.setStatus("PUBLISHING");
        outbox.setLeaseExpiresAt(LocalDateTime.now().plusSeconds(30));
        when(outboxRepository.findClaimableOutboxIds(any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(outboxId));
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));

        publisher.processPendingOutbox();
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        // Expired lease -> recovered and published
        outbox.setLeaseExpiresAt(LocalDateTime.now().minusSeconds(10));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.processPendingOutbox();
        assertEquals("PUBLISHED", outbox.getStatus());
        assertNull(outbox.getLeaseExpiresAt());
    }

    @Test
    @DisplayName("6. Exceeding MAX_OUTBOX_RETRIES marks outbox FAILED")
    void testPublish_ExceedingMaxRetries_MarksFailed() {
        outbox.setRetryCount(EInvoiceOutboxPublisher.MAX_OUTBOX_RETRIES - 1);
        when(outboxRepository.findWithLockById(outboxId)).thenReturn(Optional.of(outbox));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(false, "down"));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publishImmediately(outbox, queueMessage);

        assertEquals("FAILED", outbox.getStatus());
        assertEquals(EInvoiceOutboxPublisher.MAX_OUTBOX_RETRIES, outbox.getRetryCount());
    }
}
