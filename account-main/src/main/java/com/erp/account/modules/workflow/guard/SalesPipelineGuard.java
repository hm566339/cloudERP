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
import com.erp.account.security.CurrentUserContext;
import com.erp.account.security.authorization.AuthenticatedUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Centralized role & lifecycle prerequisite guard for the Quotations -> PI -> Sales Order -> Delivery Challan -> Sales Invoice -> Receipt Voucher pipeline.
 */
@Slf4j
public final class SalesPipelineGuard {

    private static final Set<String> MANAGER_APPROVAL_ROLES = Set.of(
            "SYSTEM_ADMIN", "SUPER_ADMIN", "OWNER", "COMPANY_ADMIN", "ADMIN",
            "SALES_MANAGER", "FINANCE_MANAGER", "CFO"
    );

    private static final Set<String> PI_TRANSFER_ROLES = Set.of(
            "SYSTEM_ADMIN", "SUPER_ADMIN", "OWNER", "COMPANY_ADMIN", "ADMIN",
            "SALES_MANAGER", "FINANCE_MANAGER", "ACCOUNTANT", "SALES_EXECUTIVE",
            "AR_EXECUTIVE", "CFO"
    );

    private static final Set<String> BLOCKED_WORKFLOW_STATUSES = Set.of(
            "PENDING", "IN_PROGRESS", "REJECTED", "CHANGES_REQUESTED", "RETURNED", "CANCELLED"
    );

    private SalesPipelineGuard() {
    }

    /**
     * Ensures the active authenticated user has Sales Manager / authorized approver role
     * before approving a Quotation. Skipped when invoked without an interactive user session
     * (e.g. unit tests without SecurityContext or internal workflow callbacks).
     */
    public static void assertCanApproveQuotation(UUID assignedSalesManagerId) {
        if (!isEnforceableUserSession()) {
            return;
        }
        if (CurrentUserContext.isSystemAdmin() || CurrentUserContext.isOwner()) {
            return;
        }
        UUID currentUserId = CurrentUserContext.getUserId();
        if (assignedSalesManagerId != null && assignedSalesManagerId.equals(currentUserId)) {
            return;
        }
        if (hasAnyActiveRole(MANAGER_APPROVAL_ROLES) || hasPermission("QUOTATIONS", "APPROVE")) {
            return;
        }
        throw new ForbiddenException("Only Sales Manager or an authorized approver can approve quotations.");
    }

    /**
     * Ensures the active authenticated user holds an authorized role/permission to transfer
     * an approved/accepted Quotation into a Proforma Invoice (PI).
     */
    public static void assertCanTransferQuotationToPi() {
        if (!isEnforceableUserSession()) {
            return;
        }
        if (CurrentUserContext.isSystemAdmin() || CurrentUserContext.isOwner()) {
            return;
        }
        if (hasAnyActiveRole(PI_TRANSFER_ROLES)) {
            return;
        }
        if (hasPermission("PROFORMA_INVOICES", "TRANSFER_PI") || hasPermission("QUOTATIONS", "CONVERT")) {
            return;
        }
        throw new ForbiddenException("Your role is not authorized to transfer a Quotation to a Proforma Invoice (PI).");
    }

    /**
     * Enforces that a Quotation assigned to a Sales Manager (or with pending workflow) cannot skip approval when sending.
     */
    public static void assertQuotationReadyToSend(Quotation quotation, WorkflowClient workflowClient, UUID companyId) {
        if (quotation == null) {
            return;
        }
        WorkflowTransactionDto tx = safeGetWorkflowTx(workflowClient, companyId, "QUOTATION", quotation.getId());
        if (tx != null && isWorkflowBlocking(tx.getStatus())) {
            throw new BadRequestException("Quotation cannot be sent while workflow approval is " + tx.getStatus() + ".");
        }
        if (quotation.getSalesManagerId() != null && quotation.getApprovedBy() == null && !isWorkflowApproved(tx)) {
            throw new BadRequestException("Quotation " + label(quotation.getQuotationNumber(), quotation.getId())
                    + " requires Sales Manager approval before sending to customer.");
        }
    }

    /**
     * Enforces that a Quotation has satisfied all approval, validity, and acceptance rules
     * before direct transfer/conversion into Proforma Invoice or Sales Order.
     */
    public static void assertQuotationReadyForTransfer(Quotation quotation, WorkflowClient workflowClient, UUID companyId, String targetDocLabel) {
        if (quotation == null) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": source quotation not found.");
        }
        String quoteRef = label(quotation.getQuotationNumber(), quotation.getId());

        if (quotation.getStatus() != QuotationStatus.ACCEPTED && quotation.getStatus() != QuotationStatus.CUSTOMER_ACCEPTED) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": Quotation " + quoteRef
                    + " must be ACCEPTED or CUSTOMER_ACCEPTED first (current status: " + quotation.getStatus() + ").");
        }

        if (quotation.getValidUntil() != null && quotation.getValidUntil().isBefore(LocalDate.now())) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": Quotation " + quoteRef
                    + " expired on " + quotation.getValidUntil() + ".");
        }

        assertQuotationApprovalSatisfied(quotation, workflowClient, companyId, targetDocLabel);
    }

    /**
     * Downstream invariant check when a Quotation may already be CONVERTED (e.g. PI -> SO, SO -> Invoice, Invoice -> RV).
     */
    public static void assertUpstreamQuotationValidForDownstream(
            UUID quotationId,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId,
            String targetDocLabel) {
        if (quotationId == null || quotationRepository == null) {
            return;
        }
        Quotation quotation = quotationRepository.findByIdAndCompanyIdAndIsDeletedFalse(quotationId, companyId)
                .orElseThrow(() -> new BadRequestException(
                        "Cannot create " + targetDocLabel + ": linked Quotation " + quotationId + " does not exist or is deleted."));

        String quoteRef = label(quotation.getQuotationNumber(), quotation.getId());
        QuotationStatus st = quotation.getStatus();
        if (st == QuotationStatus.DRAFT
                || st == QuotationStatus.PENDING_APPROVAL
                || st == QuotationStatus.CHANGES_REQUESTED
                || st == QuotationStatus.REJECTED
                || st == QuotationStatus.CANCELLED
                || st == QuotationStatus.EXPIRED) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": linked Quotation " + quoteRef
                    + " is in " + st + " status and has not met approval/acceptance prerequisites.");
        }

        assertQuotationApprovalSatisfied(quotation, workflowClient, companyId, targetDocLabel);
    }

    public static void assertProformaInvoiceReadyForSalesOrder(
            ProformaInvoice pi,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId) {
        if (pi == null) {
            throw new BadRequestException("Proforma Invoice not found.");
        }
        String piRef = label(pi.getPiNumber(), pi.getId());
        if (pi.getStatus() != ProformaInvoiceStatus.CONFIRMED
                && pi.getStatus() != ProformaInvoiceStatus.APPROVED
                && pi.getStatus() != ProformaInvoiceStatus.PARTIALLY_PAID
                && pi.getStatus() != ProformaInvoiceStatus.PAID) {
            throw new BadRequestException("Only CONFIRMED or APPROVED Proforma Invoices can be converted to Sales Orders");
        }

        WorkflowTransactionDto piTx = safeGetWorkflowTx(workflowClient, companyId, "PROFORMA_INVOICE", pi.getId());
        if (piTx != null && isWorkflowBlocking(piTx.getStatus())) {
            throw new BadRequestException("Cannot create Sales Order: Proforma Invoice " + piRef
                    + " workflow approval is " + piTx.getStatus() + ".");
        }

        if (pi.getSourceQuotationId() != null) {
            assertUpstreamQuotationValidForDownstream(
                    pi.getSourceQuotationId(), quotationRepository, workflowClient, companyId, "Sales Order");
        }
    }

    public static void assertSalesOrderReadyForInvoice(
            SalesOrder so,
            ProformaInvoiceRepository proformaInvoiceRepository,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId) {
        if (so == null) {
            throw new BadRequestException("Cannot create Sales Invoice: linked Sales Order not found.");
        }
        String soRef = label(so.getSoNumber(), so.getId());
        if (so.getStatus() != SalesOrderStatus.CONFIRMED
                && so.getStatus() != SalesOrderStatus.APPROVED
                && so.getStatus() != SalesOrderStatus.COMPLETED) {
            throw new BadRequestException("Only CONFIRMED, APPROVED, or COMPLETED Sales Orders can be invoiced (Sales Order "
                    + soRef + " is " + so.getStatus() + ").");
        }

        WorkflowTransactionDto soTx = safeGetWorkflowTx(workflowClient, companyId, "SALES_ORDER", so.getId());
        if (soTx != null && isWorkflowBlocking(soTx.getStatus())) {
            throw new BadRequestException("Cannot create Sales Invoice: Sales Order " + soRef
                    + " workflow approval is " + soTx.getStatus() + ".");
        }

        if (so.getSourceProformaInvoiceId() != null && proformaInvoiceRepository != null) {
            ProformaInvoice pi = proformaInvoiceRepository.findByIdAndCompanyIdAndIsDeletedFalse(so.getSourceProformaInvoiceId(), companyId)
                    .orElse(null);
            if (pi != null && (pi.getStatus() == ProformaInvoiceStatus.DRAFT
                    || pi.getStatus() == ProformaInvoiceStatus.PENDING_APPROVAL
                    || pi.getStatus() == ProformaInvoiceStatus.REJECTED
                    || pi.getStatus() == ProformaInvoiceStatus.CANCELLED)) {
                throw new BadRequestException("Cannot create Sales Invoice: upstream Proforma Invoice "
                        + label(pi.getPiNumber(), pi.getId()) + " is in " + pi.getStatus() + " status.");
            }
        }

        if (so.getSourceQuotationId() != null) {
            assertUpstreamQuotationValidForDownstream(
                    so.getSourceQuotationId(), quotationRepository, workflowClient, companyId, "Sales Invoice");
        }
    }

    public static void assertDeliveryChallanReadyForInvoice(
            DeliveryChallan dc,
            SalesOrderRepository salesOrderRepository,
            ProformaInvoiceRepository proformaInvoiceRepository,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId) {
        if (dc == null) {
            throw new BadRequestException("Cannot create Sales Invoice: linked Delivery Challan not found.");
        }
        String dcRef = label(dc.getDcNumber(), dc.getId());
        if (dc.getStatus() != DeliveryChallanStatus.CONFIRMED && dc.getStatus() != DeliveryChallanStatus.APPROVED) {
            throw new BadRequestException("Only CONFIRMED or APPROVED Delivery Challans can be invoiced (Delivery Challan "
                    + dcRef + " is " + dc.getStatus() + ").");
        }

        WorkflowTransactionDto dcTx = safeGetWorkflowTx(workflowClient, companyId, "DELIVERY_CHALLAN", dc.getId());
        if (dcTx != null && isWorkflowBlocking(dcTx.getStatus())) {
            throw new BadRequestException("Cannot create Sales Invoice: Delivery Challan " + dcRef
                    + " workflow approval is " + dcTx.getStatus() + ".");
        }

        if (dc.getSourceSalesOrderId() != null && salesOrderRepository != null) {
            SalesOrder so = salesOrderRepository.findByIdAndCompanyIdAndIsDeletedFalse(dc.getSourceSalesOrderId(), companyId)
                    .orElseThrow(() -> new BadRequestException(
                            "Cannot create Sales Invoice: upstream Sales Order " + dc.getSourceSalesOrderId() + " not found."));
            assertSalesOrderReadyForInvoice(so, proformaInvoiceRepository, quotationRepository, workflowClient, companyId);
        }
    }

    public static void assertProformaInvoiceReadyForReceipt(
            ProformaInvoice pi,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId) {
        if (pi == null) {
            throw new BadRequestException("Proforma Invoice not found for Receipt Voucher allocation.");
        }
        String piRef = label(pi.getPiNumber(), pi.getId());
        if (pi.getStatus() == ProformaInvoiceStatus.DRAFT
                || pi.getStatus() == ProformaInvoiceStatus.PENDING_APPROVAL
                || pi.getStatus() == ProformaInvoiceStatus.REJECTED
                || pi.getStatus() == ProformaInvoiceStatus.CHANGES_REQUESTED
                || pi.getStatus() == ProformaInvoiceStatus.CANCELLED
                || pi.getStatus() == ProformaInvoiceStatus.EXPIRED) {
            throw new BadRequestException("Cannot create Receipt Voucher: Proforma Invoice " + piRef
                    + " must be CONFIRMED or APPROVED first (current status: " + pi.getStatus() + ").");
        }

        WorkflowTransactionDto piTx = safeGetWorkflowTx(workflowClient, companyId, "PROFORMA_INVOICE", pi.getId());
        if (piTx != null && isWorkflowBlocking(piTx.getStatus())) {
            throw new BadRequestException("Cannot create Receipt Voucher: Proforma Invoice " + piRef
                    + " workflow approval is " + piTx.getStatus() + ".");
        }

        if (pi.getSourceQuotationId() != null) {
            assertUpstreamQuotationValidForDownstream(
                    pi.getSourceQuotationId(), quotationRepository, workflowClient, companyId, "Receipt Voucher");
        }
    }

    public static void assertInvoiceChainValidForReceipt(
            SalesInvoice invoice,
            SalesOrderRepository salesOrderRepository,
            ProformaInvoiceRepository proformaInvoiceRepository,
            QuotationRepository quotationRepository,
            WorkflowClient workflowClient,
            UUID companyId) {
        if (invoice == null) {
            return;
        }
        if (invoice.getSourceSalesOrderId() != null && salesOrderRepository != null) {
            SalesOrder so = salesOrderRepository.findByIdAndCompanyIdAndIsDeletedFalse(invoice.getSourceSalesOrderId(), companyId)
                    .orElse(null);
            if (so != null) {
                if (so.getStatus() == SalesOrderStatus.DRAFT
                        || so.getStatus() == SalesOrderStatus.PENDING_APPROVAL
                        || so.getStatus() == SalesOrderStatus.REJECTED
                        || so.getStatus() == SalesOrderStatus.CANCELLED
                        || so.getStatus() == SalesOrderStatus.CHANGES_REQUESTED) {
                    throw new BadRequestException("Cannot create Receipt Voucher: linked Sales Order "
                            + label(so.getSoNumber(), so.getId()) + " is in " + so.getStatus() + " status.");
                }
                if (so.getSourceProformaInvoiceId() != null && proformaInvoiceRepository != null) {
                    ProformaInvoice pi = proformaInvoiceRepository
                            .findByIdAndCompanyIdAndIsDeletedFalse(so.getSourceProformaInvoiceId(), companyId)
                            .orElse(null);
                    if (pi != null && (pi.getStatus() == ProformaInvoiceStatus.DRAFT
                            || pi.getStatus() == ProformaInvoiceStatus.PENDING_APPROVAL
                            || pi.getStatus() == ProformaInvoiceStatus.REJECTED
                            || pi.getStatus() == ProformaInvoiceStatus.CANCELLED)) {
                        throw new BadRequestException("Cannot create Receipt Voucher: linked Proforma Invoice "
                                + label(pi.getPiNumber(), pi.getId()) + " is in " + pi.getStatus() + " status.");
                    }
                }
                if (so.getSourceQuotationId() != null) {
                    assertUpstreamQuotationValidForDownstream(
                            so.getSourceQuotationId(), quotationRepository, workflowClient, companyId, "Receipt Voucher");
                }
            }
        }
    }

    private static void assertQuotationApprovalSatisfied(
            Quotation quotation, WorkflowClient workflowClient, UUID companyId, String targetDocLabel) {
        String quoteRef = label(quotation.getQuotationNumber(), quotation.getId());
        WorkflowTransactionDto tx = safeGetWorkflowTx(workflowClient, companyId, "QUOTATION", quotation.getId());
        if (tx != null && isWorkflowBlocking(tx.getStatus())) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": Quotation " + quoteRef
                    + " workflow approval status is " + tx.getStatus() + ". Approval must be completed first.");
        }
        if (quotation.getSalesManagerId() != null && quotation.getApprovedBy() == null && !isWorkflowApproved(tx)) {
            throw new BadRequestException("Cannot create " + targetDocLabel + ": Quotation " + quoteRef
                    + " requires Sales Manager approval.");
        }
    }

    private static WorkflowTransactionDto safeGetWorkflowTx(
            WorkflowClient workflowClient, UUID companyId, String docType, UUID docId) {
        if (workflowClient == null || companyId == null || docId == null) {
            return null;
        }
        try {
            return workflowClient.getWorkflowByDocument(companyId, docType, docId);
        } catch (Exception ex) {
            log.debug("Workflow check unavailable for {} {}: {}", docType, docId, ex.getMessage());
            return null;
        }
    }

    private static boolean isWorkflowBlocking(String status) {
        if (status == null || status.isBlank()) {
            return false;
        }
        return BLOCKED_WORKFLOW_STATUSES.contains(status.trim().toUpperCase(Locale.ROOT));
    }

    private static boolean isWorkflowApproved(WorkflowTransactionDto tx) {
        return tx != null && "APPROVED".equalsIgnoreCase(tx.getStatus());
    }

    private static boolean isEnforceableUserSession() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        Object principal = auth.getPrincipal();
        return principal != null && !"anonymousUser".equals(principal);
    }

    private static boolean hasAnyActiveRole(Set<String> targetRoles) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser user) {
            for (String role : targetRoles) {
                if (user.hasActiveRole(role)) {
                    return true;
                }
            }
        }
        if (auth.getAuthorities() != null) {
            for (GrantedAuthority authority : auth.getAuthorities()) {
                String raw = authority.getAuthority();
                if (raw == null) continue;
                String normalized = raw.trim().toUpperCase(Locale.ROOT);
                if (normalized.startsWith("ROLE_")) {
                    normalized = normalized.substring("ROLE_".length());
                }
                if (targetRoles.contains(normalized)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasPermission(String module, String action) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user.hasPermission(module, action);
        }
        return false;
    }

    private static String label(String number, UUID id) {
        return number != null && !number.isBlank() ? number : String.valueOf(id);
    }
}
