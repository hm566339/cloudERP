package com.erp.account.modules.einvoice;

import com.erp.account.enums.EinvoiceStatus;
import com.erp.account.enums.InvoiceStatus;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.company.repository.CompanyRepository;
import com.erp.account.modules.customer.entity.Customer;
import com.erp.account.modules.einvoice.dto.EInvoiceQueueMessage;
import com.erp.account.modules.einvoice.entity.EInvoiceAuditLog;
import com.erp.account.modules.einvoice.entity.EInvoiceJob;
import com.erp.account.modules.einvoice.entity.OrganizationEInvoiceSetting;
import com.erp.account.modules.einvoice.enums.EInvoiceAction;
import com.erp.account.modules.einvoice.provider.MockEInvoiceProvider;
import com.erp.account.modules.einvoice.repository.CompanyEInvoiceConfigRepository;
import com.erp.account.modules.einvoice.repository.EInvoiceAuditLogRepository;
import com.erp.account.modules.einvoice.repository.EInvoiceJobRepository;
import com.erp.account.modules.einvoice.repository.OrganizationEInvoiceSettingRepository;
import com.erp.account.modules.einvoice.service.EInvoicePayloadBuilder;
import com.erp.account.modules.einvoice.service.EInvoiceWorker;
import com.erp.account.modules.gst.entity.GstRegistration;
import com.erp.account.modules.gst.repository.GstRegistrationRepository;
import com.erp.account.modules.salesinvoice.entity.SalesInvoice;
import com.erp.account.modules.salesinvoice.entity.SalesInvoiceItem;
import com.erp.account.modules.salesinvoice.repository.SalesInvoiceRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EInvoiceWorkerAndMessagingTest {

    @Mock
    private EInvoiceJobRepository jobRepository;
    @Mock
    private SalesInvoiceRepository salesInvoiceRepository;
    @Mock
    private GstRegistrationRepository gstRegistrationRepository;
    @Mock
    private CompanyEInvoiceConfigRepository configRepository;
    @Mock
    private EInvoiceAuditLogRepository auditLogRepository;
    @Mock
    private OrganizationEInvoiceSettingRepository organizationSettingRepository;
    @Mock
    private CompanyRepository companyRepository;

    private EInvoicePayloadBuilder payloadBuilder;
    private MockEInvoiceProvider mockProvider;
    private EInvoiceWorker worker;
    private ObjectMapper objectMapper;

    private UUID companyId;
    private UUID invoiceId;
    private UUID jobId;
    private UUID gstRegId;
    private EInvoiceJob queuedJob;
    private SalesInvoice salesInvoice;
    private GstRegistration gstRegistration;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockProvider = new MockEInvoiceProvider(objectMapper);
        payloadBuilder = new EInvoicePayloadBuilder();

        worker = new EInvoiceWorker(
                jobRepository,
                salesInvoiceRepository,
                gstRegistrationRepository,
                configRepository,
                auditLogRepository,
                payloadBuilder,
                List.of(mockProvider)
        );
        worker.setOrganizationSettingRepository(organizationSettingRepository);
        worker.setCompanyRepository(companyRepository);

        companyId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        lenient().when(companyRepository.findById(companyId)).thenReturn(Optional.of(
                Company.builder().id(companyId).organizationId(orgId).build()));
        lenient().when(organizationSettingRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(
                OrganizationEInvoiceSetting.builder().organizationId(orgId).einvoiceEnabled(true).build()));
        invoiceId = UUID.randomUUID();
        jobId = UUID.randomUUID();
        gstRegId = UUID.randomUUID();

        gstRegistration = GstRegistration.builder()
                .id(gstRegId)
                .companyId(companyId)
                .gstin("27AAAAA0000A1Z5")
                .legalName("Acme Ltd")
                .isDefault(true)
                .build();
        gstRegistration.setIsDeleted(false);

        Customer customer = Customer.builder()
                .id(UUID.randomUUID())
                .customerName("Buyer Corp")
                .gstin("29BBBBB1111B1Z2")
                .build();

        SalesInvoiceItem item = SalesInvoiceItem.builder()
                .id(UUID.randomUUID())
                .itemName("Server Hardware")
                .hsnSacMaster(com.erp.account.modules.hsnsacmaster.entity.HsnSacMaster.builder().code("84713010").build())
                .quantity(new BigDecimal("1"))
                .unitPrice(new BigDecimal("50000.00"))
                .taxableAmount(new BigDecimal("50000.00"))
                .igstAmount(new BigDecimal("9000.00"))
                .totalAmount(new BigDecimal("59000.00"))
                .build();

        salesInvoice = SalesInvoice.builder()
                .id(invoiceId)
                .companyId(companyId)
                .invoiceNumber("INV-1001")
                .invoiceDate(LocalDate.now())
                .status(InvoiceStatus.APPROVED)
                .einvoiceStatus(EinvoiceStatus.QUEUED)
                .customer(customer)
                .subtotal(new BigDecimal("50000.00"))
                .taxAmount(new BigDecimal("9000.00"))
                .totalAmount(new BigDecimal("59000.00"))
                .salesInvoiceItems(new HashSet<>(Set.of(item)))
                .build();
        salesInvoice.setIsDeleted(false);

        queuedJob = EInvoiceJob.builder()
                .id(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .status(EinvoiceStatus.QUEUED)
                .idempotencyKey("KEY-1001")
                .retryCount(0)
                .maxRetries(3)
                .isMock(true)
                .build();
    }

    @Test
    @DisplayName("1. Asynchronous worker processes RabbitMQ message, generates MOCK IRN and updates both job and invoice")
    void testWorkerProcessesQueueMessageSuccessfully() {
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(gstRegistration));
        when(configRepository.findAllByCompanyIdAndGstRegistrationIdAndIsActiveTrue(companyId, gstRegId))
                .thenReturn(Collections.emptyList());

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .idempotencyKey("KEY-1001")
                .attempt(1)
                .timestamp(LocalDateTime.now())
                .build();

        worker.processEInvoiceGeneration(msg);

        // Verify Job was updated to GENERATED
        assertEquals(EinvoiceStatus.GENERATED, queuedJob.getStatus());
        assertNotNull(queuedJob.getIrn());
        assertTrue(queuedJob.getIrn().startsWith("MOCK-IRN-"));
        assertNotNull(queuedJob.getAckNumber());
        assertTrue(queuedJob.getAckNumber().startsWith("MOCK-ACK-"));
        assertTrue(queuedJob.getSignedQrCode().startsWith("MOCK-SIGNED-QR-JWT"));

        // Verify Invoice was updated to GENERATED
        assertEquals(EinvoiceStatus.GENERATED, salesInvoice.getEinvoiceStatus());
        assertEquals(queuedJob.getIrn(), salesInvoice.getIrn());
        assertEquals(queuedJob.getAckNumber(), salesInvoice.getAckNo());
        assertTrue(salesInvoice.getIsMockEinvoice());

        verify(jobRepository, atLeastOnce()).save(queuedJob);
        verify(salesInvoiceRepository, atLeastOnce()).save(salesInvoice);
        verify(auditLogRepository).save(any(EInvoiceAuditLog.class));
    }

    @Test
    @DisplayName("2. Idempotent duplicate delivery: Skips reprocessing when job is already GENERATED")
    void testWorkerDuplicateDelivery_SkipsWhenAlreadyGenerated() {
        queuedJob.setStatus(EinvoiceStatus.GENERATED);
        queuedJob.setIrn("MOCK-IRN-EXISTING");

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);

        verify(salesInvoiceRepository, never()).findById(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    @DisplayName("3. Tenant isolation in background worker: Rejects message if tenant does not match job entity")
    void testWorkerTenantIsolation_AbortsOnTenantMismatch() {
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));

        UUID maliciousCompanyId = UUID.randomUUID();
        EInvoiceQueueMessage spoofedMsg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(maliciousCompanyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(spoofedMsg);

        assertEquals(EinvoiceStatus.FAILED, queuedJob.getStatus());
        assertEquals("Tenant security violation", queuedJob.getFailureReason());
        verify(salesInvoiceRepository, never()).findById(any());
    }

    @Test
    @DisplayName("4. Ambiguous timeout handling: Sets RECONCILIATION_REQUIRED instead of blindly retrying")
    void testWorkerTimeoutAmbiguous_SetsReconciliationRequired() {
        salesInvoice.setInvoiceNumber("SIMULATE_TIMEOUT");

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(gstRegistration));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);

        assertEquals(EinvoiceStatus.RECONCILIATION_REQUIRED, queuedJob.getStatus());
        assertEquals(EinvoiceStatus.RECONCILIATION_REQUIRED, salesInvoice.getEinvoiceStatus());
        verify(auditLogRepository).save(any(EInvoiceAuditLog.class));
    }

    @Test
    @DisplayName("5. Duplicate submission error (2150): Automatically queries details and syncs existing IRN")
    void testWorkerDuplicateError2150_AutomaticallyReconciles() {
        salesInvoice.setInvoiceNumber("SIMULATE_DUPLICATE");

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(gstRegistration));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);

        // Should recover and set GENERATED after querying details
        assertEquals(EinvoiceStatus.GENERATED, queuedJob.getStatus());
        assertEquals(EinvoiceStatus.GENERATED, salesInvoice.getEinvoiceStatus());
        assertEquals("MOCK-ACK-RECONCILED", salesInvoice.getAckNo());
    }

    @Test
    @DisplayName("6. Invoice already generated with IRN: Synchronizes job and exits safely without provider invocation")
    void testWorker_InvoiceAlreadyHasIrn_SynchronizesJobAndExits() {
        salesInvoice.setEinvoiceStatus(EinvoiceStatus.GENERATED);
        salesInvoice.setIrn("MOCK-IRN-EXISTING-ALREADY");
        salesInvoice.setAckNo("MOCK-ACK-9999");
        salesInvoice.setAckDate(LocalDateTime.now());
        salesInvoice.setSignedQrCode("MOCK-QR-9999");
        salesInvoice.setSignedInvoice("MOCK-INVOICE-9999");

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);

        assertEquals(EinvoiceStatus.GENERATED, queuedJob.getStatus());
        assertEquals("MOCK-IRN-EXISTING-ALREADY", queuedJob.getIrn());
        assertEquals("MOCK-ACK-9999", queuedJob.getAckNumber());
        verify(jobRepository).save(queuedJob);
        // Provider should never have been invoked because audit log is never created
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    @DisplayName("7. Queued job when Organization E-Invoice is disabled: fails job safely without calling provider or corrupting invoice")
    void testWorker_OrganizationDisabled_BlocksQueuedJobSafely() {
        UUID orgId = UUID.randomUUID();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(
                Company.builder().id(companyId).organizationId(orgId).build()));
        when(organizationSettingRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(
                OrganizationEInvoiceSetting.builder().organizationId(orgId).einvoiceEnabled(false).build()));

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);

        assertEquals(EinvoiceStatus.FAILED, queuedJob.getStatus());
        assertEquals("Organization E-Invoice is disabled", queuedJob.getFailureReason());
        assertEquals(EinvoiceStatus.FAILED, salesInvoice.getEinvoiceStatus());
        verify(auditLogRepository).save(argThat(log -> log.getAction() == EInvoiceAction.BLOCKED_DISABLED));
        verify(gstRegistrationRepository, never()).findById(any());
    }

    @Test
    @DisplayName("8. Worker strict environment isolation: PRODUCTION message does not fall back to SANDBOX config")
    void testWorker_StrictEnvironmentIsolation_NoFallback() {
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(gstRegistration));
        when(configRepository.findByCompanyIdAndGstRegistrationIdAndEnvironmentAndIsActiveTrue(
                companyId, gstRegId, "PRODUCTION")).thenReturn(Optional.empty());

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .environment("PRODUCTION")
                .build();

        worker.processEInvoiceGeneration(msg);

        assertEquals(EinvoiceStatus.FAILED, queuedJob.getStatus());
        assertTrue(queuedJob.getFailureReason().contains("PRODUCTION"));
        assertEquals(EinvoiceStatus.FAILED, salesInvoice.getEinvoiceStatus());
    }

    @Test
    @DisplayName("9. Idempotent skip for RECONCILIATION_REQUIRED and bounded retry limit enforcement")
    void testWorker_SkipsReconciliationRequired_AndEnforcesMaxRetryBound() {
        queuedJob.setStatus(EinvoiceStatus.RECONCILIATION_REQUIRED);
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        worker.processEInvoiceGeneration(msg);
        verify(salesInvoiceRepository, never()).findById(any());

        // Bounded retry test
        queuedJob.setStatus(EinvoiceStatus.QUEUED);
        queuedJob.setRetryCount(5);
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));

        worker.processEInvoiceGeneration(msg);

        assertEquals(EinvoiceStatus.FAILED, queuedJob.getStatus());
        assertTrue(queuedJob.getFailureReason().contains("Maximum retry attempts"));
        assertEquals(EinvoiceStatus.FAILED, salesInvoice.getEinvoiceStatus());
    }

    @Test
    @DisplayName("10. Crash recovery: Crash before provider fails safely; redelivery when invoice already GENERATED syncs job without duplicate provider call")
    void testWorker_CrashRecoveryAndRedelivery() {
        // Case A: Crash before provider execution (payload builder failure)
        when(jobRepository.findById(jobId)).thenReturn(Optional.of(queuedJob));
        when(salesInvoiceRepository.findById(invoiceId)).thenReturn(Optional.of(salesInvoice));
        when(gstRegistrationRepository.findById(gstRegId)).thenReturn(Optional.of(gstRegistration));

        EInvoicePayloadBuilder crashingBuilder = new EInvoicePayloadBuilder() {
            @Override
            public com.erp.account.modules.einvoice.provider.dto.EInvoiceCanonicalPayload build(
                    com.erp.account.modules.salesinvoice.entity.SalesInvoice inv,
                    com.erp.account.modules.gst.entity.GstRegistration reg) {
                throw new RuntimeException("Simulated worker crash before provider");
            }
        };
        EInvoiceWorker crashingWorker = new EInvoiceWorker(
                jobRepository, salesInvoiceRepository, gstRegistrationRepository,
                configRepository, auditLogRepository, crashingBuilder,
                List.of(mockProvider), null);
        crashingWorker.setOrganizationSettingRepository(organizationSettingRepository);
        crashingWorker.setCompanyRepository(companyRepository);

        EInvoiceQueueMessage msg = EInvoiceQueueMessage.builder()
                .jobId(jobId)
                .companyId(companyId)
                .invoiceId(invoiceId)
                .gstRegistrationId(gstRegId)
                .build();

        crashingWorker.processEInvoiceGeneration(msg);
        assertEquals(EinvoiceStatus.FAILED, queuedJob.getStatus());
        assertTrue(queuedJob.getFailureReason().contains("Simulated worker crash before provider"));

        // Case B: Redelivery after invoice was already marked GENERATED -> job syncs without calling provider again
        queuedJob.setStatus(EinvoiceStatus.PROCESSING);
        salesInvoice.setEinvoiceStatus(EinvoiceStatus.GENERATED);
        salesInvoice.setIrn("MOCK-IRN-RECOVERED");
        salesInvoice.setAckNo("ACK-999");

        worker.processEInvoiceGeneration(msg);
        assertEquals(EinvoiceStatus.GENERATED, queuedJob.getStatus());
        assertEquals("MOCK-IRN-RECOVERED", queuedJob.getIrn());
        verify(auditLogRepository, never()).save(any());
    }
}
