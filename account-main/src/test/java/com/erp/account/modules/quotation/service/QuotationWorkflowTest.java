package com.erp.account.modules.quotation.service;

import com.erp.account.common.exception.BadRequestException;
import com.erp.account.modules.quotation.entity.Quotation;
import com.erp.account.modules.quotation.entity.QuotationStatus;
import com.erp.account.modules.quotation.repository.QuotationRepository;
import com.erp.account.modules.quotation.mapper.QuotationMapper;
import com.erp.account.modules.quotation.service.impl.QuotationServiceImpl;
import com.erp.account.util.TenantUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.erp.account.integration.workflow.client.WorkflowClient;
import com.erp.account.integration.workflow.dto.WorkflowTransactionDto;
import com.erp.account.email.service.QuotationEmailService;
import com.erp.account.modules.quotation.service.QuotationPdfService;
import com.erp.account.modules.quotation.dto.response.QuotationResponse;
import com.erp.account.modules.quotation.exception.QuotationNotFoundException;

@ExtendWith(MockitoExtension.class)
class QuotationWorkflowTest {

    @Mock
    private QuotationRepository quotationRepository;

    @Mock
    private QuotationMapper quotationMapper;

    @Mock
    private WorkflowClient workflowClient;

    @Mock
    private QuotationEmailService quotationEmailService;

    @Mock
    private QuotationPdfService quotationPdfService;

    @InjectMocks
    private QuotationServiceImpl quotationService;

    private UUID companyId;
    private UUID quotationId;
    private Quotation quotation;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        quotationId = UUID.randomUUID();

        quotation = new Quotation();
        quotation.setId(quotationId);
        quotation.setCompanyId(companyId);
        quotation.setQuotationNumber("QT-2026-001");
        quotation.setStatus(QuotationStatus.DRAFT);
        quotation.setIsDeleted(false);
    }

    @Test
    void testChangeStatus_DraftToSent_Success() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantUtils.when(TenantUtils::getCurrentUserId).thenReturn(UUID.randomUUID());
            
            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            
            assertDoesNotThrow(() -> {
                quotationService.changeStatus(companyId, quotationId, QuotationStatus.SENT);
            });
            assertEquals(QuotationStatus.SENT, quotation.getStatus());
        }
    }

    @Test
    void testChangeStatus_AcceptedToDraft_Fails() {
        quotation.setStatus(QuotationStatus.ACCEPTED);
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            
            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            
            BadRequestException exception = assertThrows(BadRequestException.class, () -> {
                quotationService.changeStatus(companyId, quotationId, QuotationStatus.DRAFT);
            });
            assertTrue(exception.getMessage().contains("Invalid status transition"));
        }
    }

    @Test
    void testChangeStatus_RejectedToAccepted_Fails() {
        quotation.setStatus(QuotationStatus.REJECTED);
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            
            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            
            assertThrows(BadRequestException.class, () -> {
                quotationService.changeStatus(companyId, quotationId, QuotationStatus.ACCEPTED);
            });
        }
    }

    @Test
    void testDeleteQuotation_Draft_Success() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            
            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            
            assertDoesNotThrow(() -> quotationService.deleteQuotation(companyId, quotationId));
            assertTrue(quotation.getIsDeleted());
        }
    }

    @Test
    void testDeleteQuotation_Accepted_Fails() {
        quotation.setStatus(QuotationStatus.ACCEPTED);
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            
            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            
            BadRequestException exception = assertThrows(BadRequestException.class, () -> {
                quotationService.deleteQuotation(companyId, quotationId);
            });
            assertTrue(exception.getMessage().contains("Only DRAFT quotations can be deleted"));
        }
    }

    @Test
    void testIsEditable_OnlyDraft() {
        quotation.setStatus(QuotationStatus.DRAFT);
        assertTrue(quotation.isEditable());

        quotation.setStatus(QuotationStatus.SENT);
        assertFalse(quotation.isEditable());

        quotation.setStatus(QuotationStatus.ACCEPTED);
        assertFalse(quotation.isEditable());

        quotation.setStatus(QuotationStatus.REJECTED);
        assertFalse(quotation.isEditable());

        quotation.setStatus(QuotationStatus.CANCELLED);
        assertFalse(quotation.isEditable());

        quotation.setStatus(QuotationStatus.EXPIRED);
        assertFalse(quotation.isEditable());
    }

    @Test
    void testSubmitForApproval_Success() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(null);

            quotationService.submitForApproval(companyId, quotationId, "Please review quote");

            Mockito.verify(workflowClient, Mockito.times(1)).submitWorkflow(
                    org.mockito.ArgumentMatchers.eq(companyId), org.mockito.ArgumentMatchers.eq("QUOTATION"), org.mockito.ArgumentMatchers.eq(quotationId), org.mockito.ArgumentMatchers.eq("QT-2026-001"), org.mockito.ArgumentMatchers.eq("Please review quote"), any(), any(), any());
        }
    }

    @Test
    void testSubmitForApproval_DuplicateFails() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            WorkflowTransactionDto existingTx = WorkflowTransactionDto.builder()
                    .id(UUID.randomUUID())
                    .status("PENDING")
                    .build();
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(existingTx);

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    quotationService.submitForApproval(companyId, quotationId, "Duplicate"));
            assertTrue(ex.getMessage().contains("already submitted"));
        }
    }

    @Test
    void testApproveQuotation_BlockedWhenPendingWorkflow() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            WorkflowTransactionDto activeTx = WorkflowTransactionDto.builder()
                    .id(UUID.randomUUID())
                    .status("PENDING")
                    .build();
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(activeTx);

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    quotationService.approveQuotation(companyId, quotationId));
            assertTrue(ex.getMessage().contains("workflow approval is pending"));
        }
    }

    @Test
    void testApproveQuotation_SuccessWhenNoPendingWorkflow() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantUtils.when(TenantUtils::getCurrentUserId).thenReturn(UUID.randomUUID());

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(null);
            when(quotationRepository.save(any())).thenReturn(quotation);

            assertDoesNotThrow(() -> quotationService.approveQuotation(companyId, quotationId));
            assertEquals(QuotationStatus.APPROVED, quotation.getStatus());
        }
    }

    @Test
    void testSendQuotation_SuccessWhenNoPendingWorkflow() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantUtils.when(TenantUtils::getCurrentUserId).thenReturn(UUID.randomUUID());

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(null);
            when(quotationRepository.save(any())).thenReturn(quotation);
            when(quotationMapper.toResponse(any())).thenReturn(new QuotationResponse());

            assertDoesNotThrow(() -> quotationService.sendQuotation(companyId, quotationId));
            assertEquals(QuotationStatus.SENT, quotation.getStatus());
        }
    }

    @Test
    void testSendQuotation_BlockedWhenPendingWorkflow() {
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);

            WorkflowTransactionDto activeTx = WorkflowTransactionDto.builder()
                    .id(UUID.randomUUID())
                    .status("PENDING")
                    .build();
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(activeTx);

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    quotationService.sendQuotation(companyId, quotationId));
            assertTrue(ex.getMessage().contains("workflow approval is pending"));
        }
    }

    @Test
    void testSendQuotation_CompanyMismatch_ThrowsNotFound() {
        UUID otherCompanyId = UUID.randomUUID();
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(otherCompanyId)).thenReturn(otherCompanyId);

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, otherCompanyId))
                    .thenReturn(Optional.empty());

            assertThrows(QuotationNotFoundException.class, () ->
                    quotationService.sendQuotation(otherCompanyId, quotationId));
        }
    }

    @Test
    void testSubmitForApproval_PublishesCreatorContextAndDomainEvent() {
        UUID creatorId = UUID.randomUUID();
        com.erp.account.security.CurrentUserContext.setUserId(creatorId);
        com.erp.account.security.CurrentUserContext.setUsername("rohit.sales");
        com.erp.account.security.CurrentUserContext.setUserFullName("Rohit Sales");
        try (MockedStatic<TenantUtils> tenantUtils = Mockito.mockStatic(TenantUtils.class)) {
            tenantUtils.when(() -> TenantUtils.resolveCompanyId(companyId)).thenReturn(companyId);
            tenantUtils.when(TenantUtils::getCurrentUserId).thenReturn(creatorId);

            when(quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId))
                    .thenReturn(Optional.of(quotation));
            when(workflowClient.getWorkflowByDocument(companyId, "QUOTATION", quotationId))
                    .thenReturn(null);
            when(quotationRepository.save(any())).thenReturn(quotation);

            quotationService.submitForApproval(companyId, quotationId, "Ready for review");

            @SuppressWarnings("unchecked")
            org.mockito.ArgumentCaptor<java.util.Map<String, Object>> metaCaptor =
                    org.mockito.ArgumentCaptor.forClass(java.util.Map.class);
            Mockito.verify(workflowClient).submitWorkflow(
                    org.mockito.ArgumentMatchers.eq(companyId),
                    org.mockito.ArgumentMatchers.eq("QUOTATION"),
                    org.mockito.ArgumentMatchers.eq(quotationId),
                    org.mockito.ArgumentMatchers.eq("QT-2026-001"),
                    org.mockito.ArgumentMatchers.eq("Ready for review"),
                    any(),
                    any(),
                    metaCaptor.capture());

            assertEquals("Rohit Sales", metaCaptor.getValue().get("createdByName"));
            assertEquals(creatorId.toString(), metaCaptor.getValue().get("createdByUserId"));

            @SuppressWarnings("unchecked")
            org.mockito.ArgumentCaptor<java.util.Map<String, Object>> eventPayloadCaptor =
                    org.mockito.ArgumentCaptor.forClass(java.util.Map.class);
            Mockito.verify(workflowClient).publishDomainEvent(
                    org.mockito.ArgumentMatchers.eq(companyId),
                    org.mockito.ArgumentMatchers.eq("quotation.submitted"),
                    org.mockito.ArgumentMatchers.eq("QUOTATION"),
                    org.mockito.ArgumentMatchers.eq(quotationId),
                    org.mockito.ArgumentMatchers.eq("QT-2026-001"),
                    eventPayloadCaptor.capture());

            assertEquals("Rohit Sales", eventPayloadCaptor.getValue().get("createdByName"));
            assertEquals(creatorId.toString(), eventPayloadCaptor.getValue().get("createdByUserId"));
        } finally {
            com.erp.account.security.CurrentUserContext.clear();
        }
    }
}
