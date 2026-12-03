package com.erp.account.integration.workflow;

import com.erp.account.enums.PaymentMode;
import com.erp.account.enums.ReceiptVoucherStatus;
import com.erp.account.integration.workflow.client.SalesDomainEventHelper;
import com.erp.account.integration.workflow.client.WorkflowClient;
import com.erp.account.modules.common.repository.ReceiptAllocationRepository;
import com.erp.account.modules.company.entity.Company;
import com.erp.account.modules.customer.entity.Customer;
import com.erp.account.modules.deliverychallan.entity.DeliveryChallan;
import com.erp.account.modules.deliverychallan.entity.DeliveryChallanStatus;
import com.erp.account.modules.deliverychallan.repository.DeliveryChallanRepository;
import com.erp.account.modules.deliverychallan.service.impl.DeliveryChallanServiceImpl;
import com.erp.account.modules.integration.inventory.service.InventoryIntegrationService;
import com.erp.account.modules.proformainvoice.dto.response.ProformaInvoiceResponse;
import com.erp.account.modules.proformainvoice.entity.ProformaInvoice;
import com.erp.account.modules.proformainvoice.entity.ProformaInvoiceStatus;
import com.erp.account.modules.proformainvoice.mapper.ProformaInvoiceMapper;
import com.erp.account.modules.proformainvoice.repository.ProformaInvoiceRepository;
import com.erp.account.modules.proformainvoice.service.impl.ProformaInvoiceServiceImpl;
import com.erp.account.modules.proformainvoice.validator.ProformaInvoiceLifecycleValidator;
import com.erp.account.modules.quotation.dto.response.QuotationResponse;
import com.erp.account.modules.quotation.entity.Quotation;
import com.erp.account.modules.quotation.entity.QuotationStatus;
import com.erp.account.modules.quotation.mapper.QuotationMapper;
import com.erp.account.modules.quotation.repository.QuotationRepository;
import com.erp.account.modules.quotation.service.impl.QuotationServiceImpl;
import com.erp.account.modules.receiptvoucher.entity.ReceiptVoucher;
import com.erp.account.modules.receiptvoucher.repository.ReceiptVoucherRepository;
import com.erp.account.modules.receiptvoucher.service.ReceiptVoucherPostingService;
import com.erp.account.modules.receiptvoucher.service.ReceiptVoucherValidationService;
import com.erp.account.modules.receiptvoucher.service.impl.ReceiptVoucherServiceImpl;
import com.erp.account.util.TenantUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SalesDomainEventPublishingTest {

    @Mock
    private WorkflowClient workflowClient;

    // Quotation mocks
    @Mock
    private QuotationRepository quotationRepository;
    @Mock
    private QuotationMapper quotationMapper;
    @InjectMocks
    private QuotationServiceImpl quotationService;

    // Proforma Invoice mocks
    @Mock
    private ProformaInvoiceRepository proformaInvoiceRepository;
    @Mock
    private ProformaInvoiceLifecycleValidator piLifecycleValidator;
    @Mock
    private ProformaInvoiceMapper piMapper;
    @Mock
    private ReceiptAllocationRepository receiptAllocationRepository;
    @Mock
    private ReceiptVoucherRepository receiptVoucherRepository;
    @InjectMocks
    private ProformaInvoiceServiceImpl proformaInvoiceService;

    // Delivery Challan mocks
    @Mock
    private DeliveryChallanRepository deliveryChallanRepository;
    @Mock
    private InventoryIntegrationService inventoryIntegrationService;
    @InjectMocks
    private DeliveryChallanServiceImpl deliveryChallanService;

    // Receipt Voucher mocks
    @Mock
    private ReceiptVoucherValidationService rvValidationService;
    @Mock
    private ReceiptVoucherPostingService rvPostingService;
    @InjectMocks
    private ReceiptVoucherServiceImpl receiptVoucherService;

    private UUID companyId;
    private UUID customerId;
    private Customer customer;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        customerId = UUID.randomUUID();
        customer = Customer.builder()
                .id(customerId)
                .customerName("TechNova Client")
                .email("accounts@technova.in")
                .build();
    }

    @Test
    void testSalesDomainEventHelper_IsNonBlockingAndIncludesCustomerEmail() {
        UUID docId = UUID.randomUUID();
        doThrow(new RuntimeException("workflow-service down"))
                .when(workflowClient)
                .publishDomainEvent(any(), any(), any(), any(), any(), any());

        assertDoesNotThrow(() -> SalesDomainEventHelper.publishDocumentEvent(
                workflowClient,
                companyId,
                "sales.invoice.generated",
                "SALES_INVOICE",
                docId,
                "INV-2026-0001",
                customer,
                customerId,
                new BigDecimal("118000.00"),
                "INR",
                LocalDate.of(2026, 12, 1),
                "DRAFT",
                Map.of("invoiceId", docId.toString(), "invoiceNumber", "INV-2026-0001")
        ));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(workflowClient).publishDomainEvent(
                eq(companyId),
                eq("sales.invoice.generated"),
                eq("SALES_INVOICE"),
                eq(docId),
                eq("INV-2026-0001"),
                payloadCaptor.capture()
        );

        Map<String, Object> payload = payloadCaptor.getValue();
        assertEquals("accounts@technova.in", payload.get("customerEmail"));
        assertEquals("TechNova Client", payload.get("customerName"));
        assertEquals(new BigDecimal("118000.00"), payload.get("amount"));
        assertEquals("INR", payload.get("currency"));
    }

    @Test
    void testQuotationChangeStatus_PublishesSentAndAcceptedEvents() {
        UUID quotationId = UUID.randomUUID();
        Quotation quotation = Quotation.builder()
                .id(quotationId)
                .companyId(companyId)
                .quotationNumber("QT-2026-010")
                .quotationDate(LocalDate.of(2026, 12, 1))
                .quotationCurrency("INR")
                .totalAmount(new BigDecimal("50000.00"))
                .customerId(customerId)
                .customer(customer)
                .status(QuotationStatus.DRAFT)
                .build();

        when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                .thenReturn(Optional.of(quotation));
        when(quotationRepository.save(any(Quotation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(quotationMapper.toResponse(any(Quotation.class))).thenReturn(new QuotationResponse());

        try (MockedStatic<TenantUtils> tenantMock = Mockito.mockStatic(TenantUtils.class)) {
            tenantMock.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantMock.when(TenantUtils::getCurrentUserId).thenReturn(UUID.randomUUID());

            quotationService.changeStatus(companyId, quotationId, QuotationStatus.SENT);
            verify(workflowClient).publishDomainEvent(
                    eq(companyId), eq("quotation.sent"), eq("QUOTATION"),
                    eq(quotationId), eq("QT-2026-010"), anyMap());

            quotationService.changeStatus(companyId, quotationId, QuotationStatus.CUSTOMER_ACCEPTED);
            verify(workflowClient).publishDomainEvent(
                    eq(companyId), eq("quotation.accepted"), eq("QUOTATION"),
                    eq(quotationId), eq("QT-2026-010"), anyMap());
        }
    }

    @Test
    void testProformaInvoiceChangeStatus_Confirmed_PublishesEvent() {
        UUID piId = UUID.randomUUID();
        ProformaInvoice pi = ProformaInvoice.builder()
                .id(piId)
                .companyId(companyId)
                .piNumber("PI-2026-010")
                .piDate(LocalDate.of(2026, 12, 1))
                .currency("INR")
                .totalAmount(new BigDecimal("65000.00"))
                .customerId(customerId)
                .customer(customer)
                .status(ProformaInvoiceStatus.APPROVED)
                .build();

        when(proformaInvoiceRepository.findByIdAndCompanyIdAndIsDeletedFalse(piId, companyId))
                .thenReturn(Optional.of(pi));
        when(proformaInvoiceRepository.save(any(ProformaInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(piMapper.toResponse(any(ProformaInvoice.class))).thenReturn(new ProformaInvoiceResponse());
        when(receiptAllocationRepository.findByProformaInvoiceId(piId)).thenReturn(Collections.emptyList());
        when(receiptVoucherRepository.findByReferenceNoAndCompanyIdAndIsDeletedFalse(anyString(), eq(companyId)))
                .thenReturn(Collections.emptyList());

        try (MockedStatic<TenantUtils> tenantMock = Mockito.mockStatic(TenantUtils.class)) {
            tenantMock.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantMock.when(TenantUtils::getCurrentUserId).thenReturn(UUID.randomUUID());

            proformaInvoiceService.changeStatus(companyId, piId, ProformaInvoiceStatus.CONFIRMED);

            verify(workflowClient).publishDomainEvent(
                    eq(companyId), eq("proforma_invoice.confirmed"), eq("PROFORMA_INVOICE"),
                    eq(piId), eq("PI-2026-010"), anyMap());
        }
    }

    @Test
    void testDeliveryChallanConfirm_PublishesConfirmedEvent() {
        UUID dcId = UUID.randomUUID();
        DeliveryChallan dc = DeliveryChallan.builder()
                .id(dcId)
                .companyId(companyId)
                .dcNumber("DC-2026-022")
                .dcDate(LocalDate.of(2026, 12, 1))
                .customerId(customerId)
                .customer(customer)
                .totalAmount(new BigDecimal("42000.00"))
                .status(DeliveryChallanStatus.DRAFT)
                .build();

        when(deliveryChallanRepository.findByIdAndCompanyIdAndIsDeletedFalseWithLock(dcId, companyId))
                .thenReturn(Optional.of(dc));
        when(deliveryChallanRepository.save(any(DeliveryChallan.class))).thenAnswer(inv -> inv.getArgument(0));

        try (MockedStatic<TenantUtils> tenantMock = Mockito.mockStatic(TenantUtils.class)) {
            tenantMock.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);

            deliveryChallanService.confirmDeliveryChallan(companyId, dcId);

            verify(workflowClient).publishDomainEvent(
                    eq(companyId), eq("delivery_challan.confirmed"), eq("DELIVERY_CHALLAN"),
                    eq(dcId), eq("DC-2026-022"), anyMap());
        }
    }

    @Test
    void testReceiptVoucherPost_PublishesPaymentReceivedEvent() {
        UUID rvId = UUID.randomUUID();
        Company company = Company.builder().id(companyId).companyName("TechNova Solutions").build();
        ReceiptVoucher voucher = new ReceiptVoucher();
        voucher.setId(rvId);
        voucher.setCompany(company);
        voucher.setCustomer(customer);
        voucher.setReceiptNo("RV-2026-050");
        voucher.setReceiptDate(LocalDate.of(2026, 12, 1));
        voucher.setReceiptAmount(new BigDecimal("25000.00"));
        voucher.setPaymentMode(PaymentMode.NEFT);
        voucher.setReceiptStatus(ReceiptVoucherStatus.APPROVED);

        when(receiptVoucherRepository.findByIdAndCompanyIdAndIsDeletedFalse(rvId, companyId))
                .thenReturn(Optional.of(voucher));
        when(workflowClient.getWorkflowByDocument(companyId, "RECEIPT_VOUCHER", rvId))
                .thenReturn(null);
        when(receiptVoucherRepository.save(any(ReceiptVoucher.class))).thenAnswer(inv -> inv.getArgument(0));

        try (MockedStatic<TenantUtils> tenantMock = Mockito.mockStatic(TenantUtils.class)) {
            tenantMock.when(TenantUtils::getCurrentCompanyId).thenReturn(companyId);

            receiptVoucherService.postReceipt(rvId);

            verify(workflowClient).publishDomainEvent(
                    eq(companyId), eq("payment.received"), eq("RECEIPT_VOUCHER"),
                    eq(rvId), eq("RV-2026-050"), anyMap());
        }
    }

    @Test
    void testErpDomainEventHelper_AccountingAndPurchaseEventsIncludeStandardFieldsAndSwallowErrors() {
        UUID docId = UUID.randomUUID();
        com.erp.account.integration.workflow.client.ErpDomainEventHelper.publishAccountingEvent(
                workflowClient,
                companyId,
                "credit_note.created",
                "CREDIT_NOTE",
                docId,
                "CN-2026-001",
                new BigDecimal("55000.00"),
                "INR",
                LocalDate.of(2026, 12, 3),
                "DRAFT",
                Map.of("customerName", "Acme Corp")
        );

        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(workflowClient).publishDomainEvent(
                eq(companyId),
                eq("credit_note.created"),
                eq("CREDIT_NOTE"),
                eq(docId),
                eq("CN-2026-001"),
                payloadCaptor.capture()
        );
        Map<String, Object> captured = payloadCaptor.getValue();
        assertEquals("ACCOUNT", captured.get("module"));
        assertEquals("CN-2026-001", captured.get("documentNumber"));
        assertEquals(new BigDecimal("55000.00"), captured.get("amount"));
        assertEquals("Acme Corp", captured.get("customerName"));

        // Verify downstream workflow-service failure never throws / rolls back accounting tx
        doThrow(new RuntimeException("workflow-service unavailable"))
                .when(workflowClient).publishDomainEvent(any(), any(), any(), any(), any(), any());
        assertDoesNotThrow(() -> com.erp.account.integration.workflow.client.ErpDomainEventHelper.publishPurchaseEvent(
                workflowClient,
                companyId,
                "purchase_return.confirmed",
                "PURCHASE_RETURN",
                docId,
                "PR-2026-001",
                null,
                null,
                new BigDecimal("12000.00"),
                "INR",
                LocalDate.of(2026, 12, 3),
                "CONFIRMED",
                Collections.emptyMap()
        ));
    }
}
