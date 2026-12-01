package com.erp.account.modules.workflow.guard;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.common.exception.ForbiddenException;
import com.erp.account.integration.workflow.client.WorkflowClient;
import com.erp.account.integration.workflow.dto.WorkflowTransactionDto;
import com.erp.account.modules.deliverychallan.entity.DeliveryChallan;
import com.erp.account.modules.deliverychallan.entity.DeliveryChallanStatus;
import com.erp.account.modules.proformainvoice.entity.ProformaInvoice;
import com.erp.account.modules.proformainvoice.entity.ProformaInvoiceStatus;
import com.erp.account.modules.proformainvoice.repository.ProformaInvoiceRepository;
import com.erp.account.modules.quotation.entity.Quotation;
import com.erp.account.modules.quotation.entity.QuotationStatus;
import com.erp.account.modules.quotation.repository.QuotationRepository;
import com.erp.account.modules.salesinvoice.entity.SalesInvoice;
import com.erp.account.modules.salesorder.entity.SalesOrder;
import com.erp.account.modules.salesorder.entity.SalesOrderStatus;
import com.erp.account.modules.salesorder.repository.SalesOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesPipelineGuardTest {

    @Mock
    private WorkflowClient workflowClient;

    @Mock
    private QuotationRepository quotationRepository;

    @Mock
    private ProformaInvoiceRepository proformaInvoiceRepository;

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateWithRole(String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "user@mark2.in",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))
                )
        );
    }

    @Test
    void approveQuotation_allowsSalesManagerAndRejectsCashier() {
        authenticateWithRole("SALES_MANAGER");
        assertDoesNotThrow(() -> SalesPipelineGuard.assertCanApproveQuotation(UUID.randomUUID()));

        authenticateWithRole("CASHIER");
        assertThrows(ForbiddenException.class,
                () -> SalesPipelineGuard.assertCanApproveQuotation(UUID.randomUUID()));
    }

    @Test
    void transferToPi_allowsAuthorizedRolesAndBlocksViewerAuditorCashier() {
        authenticateWithRole("SALES_EXECUTIVE");
        assertDoesNotThrow(SalesPipelineGuard::assertCanTransferQuotationToPi);

        authenticateWithRole("FINANCE_MANAGER");
        assertDoesNotThrow(SalesPipelineGuard::assertCanTransferQuotationToPi);

        authenticateWithRole("AUDITOR");
        assertThrows(ForbiddenException.class, SalesPipelineGuard::assertCanTransferQuotationToPi);

        authenticateWithRole("VIEWER");
        assertThrows(ForbiddenException.class, SalesPipelineGuard::assertCanTransferQuotationToPi);

        authenticateWithRole("CASHIER");
        assertThrows(ForbiddenException.class, SalesPipelineGuard::assertCanTransferQuotationToPi);
    }

    @Test
    void transferQuotation_blocksWhenPendingManagerApprovalOrExpiredOrPendingWorkflow() {
        UUID companyId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();

        Quotation unapprovedManagerQuote = Quotation.builder()
                .id(quotationId)
                .quotationNumber("QT-101")
                .status(QuotationStatus.ACCEPTED)
                .salesManagerId(UUID.randomUUID())
                .approvedBy(null)
                .validUntil(LocalDate.now().plusDays(10))
                .build();

        BadRequestException managerEx = assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertQuotationReadyForTransfer(unapprovedManagerQuote, workflowClient, companyId, "Proforma Invoice"));
        assertTrue(managerEx.getMessage().contains("Sales Manager approval"));

        Quotation expiredQuote = Quotation.builder()
                .id(quotationId)
                .quotationNumber("QT-102")
                .status(QuotationStatus.ACCEPTED)
                .validUntil(LocalDate.now().minusDays(1))
                .build();
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertQuotationReadyForTransfer(expiredQuote, workflowClient, companyId, "Sales Order"));

        Quotation workflowPendingQuote = Quotation.builder()
                .id(quotationId)
                .quotationNumber("QT-103")
                .status(QuotationStatus.ACCEPTED)
                .validUntil(LocalDate.now().plusDays(5))
                .build();
        when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                .thenReturn(WorkflowTransactionDto.builder().id(UUID.randomUUID()).status("PENDING").build());
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertQuotationReadyForTransfer(workflowPendingQuote, workflowClient, companyId, "Proforma Invoice"));
    }

    @Test
    void downstreamGuards_blockSalesOrder_SalesInvoice_AndReceiptVoucher_whenQuotationUnapprovedOrRejected() {
        UUID companyId = UUID.randomUUID();
        UUID quoteId = UUID.randomUUID();
        UUID piId = UUID.randomUUID();
        UUID soId = UUID.randomUUID();
        UUID dcId = UUID.randomUUID();

        Quotation rejectedQuote = Quotation.builder()
                .id(quoteId)
                .quotationNumber("QT-BLOCK")
                .status(QuotationStatus.REJECTED)
                .build();
        when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quoteId, companyId))
                .thenReturn(Optional.of(rejectedQuote));

        ProformaInvoice confirmedPi = ProformaInvoice.builder()
                .id(piId)
                .piNumber("PI-101")
                .status(ProformaInvoiceStatus.CONFIRMED)
                .sourceQuotationId(quoteId)
                .build();
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertProformaInvoiceReadyForSalesOrder(confirmedPi, quotationRepository, workflowClient, companyId));

        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertProformaInvoiceReadyForReceipt(confirmedPi, quotationRepository, workflowClient, companyId));

        SalesOrder confirmedSo = SalesOrder.builder()
                .id(soId)
                .soNumber("SO-101")
                .status(SalesOrderStatus.CONFIRMED)
                .sourceQuotationId(quoteId)
                .build();
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertSalesOrderReadyForInvoice(confirmedSo, proformaInvoiceRepository, quotationRepository, workflowClient, companyId));

        when(salesOrderRepository.findByIdAndCompanyIdAndIsDeletedFalse(soId, companyId))
                .thenReturn(Optional.of(confirmedSo));
        DeliveryChallan confirmedDc = DeliveryChallan.builder()
                .id(dcId)
                .dcNumber("DC-101")
                .status(DeliveryChallanStatus.CONFIRMED)
                .sourceSalesOrderId(soId)
                .build();
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertDeliveryChallanReadyForInvoice(confirmedDc, salesOrderRepository, proformaInvoiceRepository, quotationRepository, workflowClient, companyId));

        SalesInvoice postedInv = new SalesInvoice();
        postedInv.setId(UUID.randomUUID());
        postedInv.setSourceSalesOrderId(soId);
        assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertInvoiceChainValidForReceipt(postedInv, salesOrderRepository, proformaInvoiceRepository, quotationRepository, workflowClient, companyId));
    }

    @Test
    void receiptGuard_blocksDraftProformaInvoiceAllocation() {
        UUID companyId = UUID.randomUUID();
        ProformaInvoice draftPi = ProformaInvoice.builder()
                .id(UUID.randomUUID())
                .piNumber("PI-DRAFT")
                .status(ProformaInvoiceStatus.DRAFT)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                SalesPipelineGuard.assertProformaInvoiceReadyForReceipt(draftPi, quotationRepository, workflowClient, companyId));
        assertTrue(ex.getMessage().contains("CONFIRMED or APPROVED"));
    }
}
