package com.erp.workflow.automation.service;

import com.erp.workflow.automation.compiler.DagCompiler;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateFolderRequest;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateRequest;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.SystemAdminTemplateFolderResponse;
import com.erp.workflow.automation.dto.response.SystemTemplateSyncResultResponse;
import com.erp.workflow.automation.entity.AutomationTemplateFolder;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationTemplateFolderRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.service.impl.SystemAdminAutomationTemplateServiceImpl;
import com.erp.workflow.dto.sso.CompanyRoleMappingDto;
import com.erp.workflow.exception.WorkflowValidationException;
import com.erp.workflow.security.sso.SsoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SystemAdminAutomationTemplateServiceTest {

    private Map<UUID, AutomationWorkflow> workflowStore;
    private Map<UUID, AutomationWorkflowVersion> versionStore;
    private Map<UUID, AutomationTemplateFolder> folderStore;
    private AutomationWorkflowRepository workflowRepository;
    private AutomationWorkflowVersionRepository versionRepository;
    private AutomationTemplateFolderRepository folderRepository;
    private SystemAdminAutomationTemplateServiceImpl templateService;
    private List<UUID> ssoCompanyIds;

    @BeforeEach
    void setUp() {
        workflowStore = new LinkedHashMap<>();
        versionStore = new LinkedHashMap<>();
        folderStore = new LinkedHashMap<>();
        ssoCompanyIds = new ArrayList<>();

        workflowRepository = (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationWorkflow w = (AutomationWorkflow) args[0];
                        if (w.getId() == null) w.setId(UUID.randomUUID());
                        workflowStore.put(w.getId(), w);
                        return w;
                    }
                    if ("findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        AutomationWorkflowStatus status = (AutomationWorkflowStatus) args[0];
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && w.getStatus() == status && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIdAndIsSystemTemplateTrueAndIsDeletedFalse".equals(m)) {
                        UUID id = (UUID) args[0];
                        AutomationWorkflow w = workflowStore.get(id);
                        return (w != null && w.isSystemTemplate() && !Boolean.TRUE.equals(w.getIsDeleted()))
                                ? Optional.of(w) : Optional.empty();
                    }
                    if ("existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse".equals(m)) {
                        String key = (String) args[0];
                        return workflowStore.values().stream()
                                .anyMatch(w -> w.isSystemTemplate() && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByTemplateKeyAndIsSystemTemplateTrueAndIdNotAndIsDeletedFalse".equals(m)) {
                        String key = (String) args[0];
                        UUID id = (UUID) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> w.isSystemTemplate() && !id.equals(w.getId()) && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String key = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndSourceTemplateIdAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        UUID srcId = (UUID) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && srcId.equals(w.getSourceTemplateId()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String key = (String) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .findFirst();
                    }
                    if ("findFirstByCompanyIdAndSourceTemplateIdAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        UUID srcId = (UUID) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && srcId.equals(w.getSourceTemplateId()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .findFirst();
                    }
                    if ("existsByCompanyIdAndNameAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String name = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && name.equalsIgnoreCase(w.getName()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("findDistinctCompanyIds".equals(m)) {
                        return workflowStore.values().stream()
                                .map(AutomationWorkflow::getCompanyId)
                                .filter(Objects::nonNull)
                                .distinct()
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndFolderIdAndIsDeletedFalse".equals(m)) {
                        UUID fId = (UUID) args[0];
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && fId.equals(w.getFolderId()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndFolderNameIgnoreCaseAndIsDeletedFalse".equals(m)) {
                        String fname = (String) args[0];
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && w.getFolderName() != null && fname.equalsIgnoreCase(w.getFolderName()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    return null;
                }
        );

        versionRepository = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> {
                    if ("save".equals(method.getName())) {
                        AutomationWorkflowVersion v = (AutomationWorkflowVersion) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        versionStore.put(v.getId(), v);
                        return v;
                    }
                    return null;
                }
        );

        SsoService ssoService = (SsoService) Proxy.newProxyInstance(
                SsoService.class.getClassLoader(),
                new Class<?>[]{SsoService.class},
                (proxy, method, args) -> {
                    if ("getActiveOrganizationIds".equals(method.getName())) {
                        return ssoCompanyIds.isEmpty() ? List.of() : List.of(UUID.randomUUID());
                    }
                    if ("getCompanyRoleMappings".equals(method.getName())) {
                        return ssoCompanyIds.stream()
                                .map(cId -> CompanyRoleMappingDto.builder().companyId(cId).companyCode("COMP").build())
                                .toList();
                    }
                    return null;
                }
        );

        folderRepository = (AutomationTemplateFolderRepository) Proxy.newProxyInstance(
                AutomationTemplateFolderRepository.class.getClassLoader(),
                new Class<?>[]{AutomationTemplateFolderRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationTemplateFolder f = (AutomationTemplateFolder) args[0];
                        if (f.getId() == null) f.setId(UUID.randomUUID());
                        folderStore.put(f.getId(), f);
                        return f;
                    }
                    if ("findByIsDeletedFalseOrderByDisplayOrderAscNameAsc".equals(m)) {
                        return folderStore.values().stream()
                                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()))
                                .sorted(Comparator.comparingInt((AutomationTemplateFolder f) -> f.getDisplayOrder() != null ? f.getDisplayOrder() : 0)
                                        .thenComparing(AutomationTemplateFolder::getName, String.CASE_INSENSITIVE_ORDER))
                                .toList();
                    }
                    if ("findByIdAndIsDeletedFalse".equals(m)) {
                        UUID id = (UUID) args[0];
                        AutomationTemplateFolder f = folderStore.get(id);
                        return (f != null && !Boolean.TRUE.equals(f.getIsDeleted())) ? Optional.of(f) : Optional.empty();
                    }
                    if ("findByParentFolderIdAndIsDeletedFalseOrderByDisplayOrderAscNameAsc".equals(m)) {
                        UUID parentId = (UUID) args[0];
                        return folderStore.values().stream()
                                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && Objects.equals(parentId, f.getParentFolderId()))
                                .toList();
                    }
                    if ("existsByParentFolderIdAndNameIgnoreCaseAndIsDeletedFalse".equals(m)) {
                        UUID parentId = (UUID) args[0];
                        String name = (String) args[1];
                        return folderStore.values().stream()
                                .anyMatch(f -> !Boolean.TRUE.equals(f.getIsDeleted())
                                        && Objects.equals(parentId, f.getParentFolderId())
                                        && name.equalsIgnoreCase(f.getName()));
                    }
                    if ("existsByParentFolderIdAndNameIgnoreCaseAndIdNotAndIsDeletedFalse".equals(m)) {
                        UUID parentId = (UUID) args[0];
                        String name = (String) args[1];
                        UUID id = (UUID) args[2];
                        return folderStore.values().stream()
                                .anyMatch(f -> !Boolean.TRUE.equals(f.getIsDeleted())
                                        && !id.equals(f.getId())
                                        && Objects.equals(parentId, f.getParentFolderId())
                                        && name.equalsIgnoreCase(f.getName()));
                    }
                    if ("findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse".equals(m)) {
                        String name = (String) args[0];
                        return folderStore.values().stream()
                                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted())
                                        && f.getParentFolderId() == null
                                        && name.equalsIgnoreCase(f.getName()))
                                .findFirst();
                    }
                    return null;
                }
        );

        templateService = new SystemAdminAutomationTemplateServiceImpl(workflowRepository, versionRepository, new ObjectMapper());
        templateService.setSsoService(ssoService);
        templateService.setTemplateFolderRepository(folderRepository);
    }

    @Test
    void testSeedsBuiltInDefaultTemplatesIdempotently() {
        List<AutomationWorkflowResponse> first = templateService.listSystemTemplates();
        assertEquals(48, first.size());
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVAL_FLOW.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVED_AUTO_PI.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_REJECTED_REVISE_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_SALES_ORDER_APPROVED_AUTO_INVOICE.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_SALES_ORDER_APPROVAL_AND_STOCK_CHECK.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_PROFORMA_INVOICE_APPROVAL_AND_SO_HANDOFF.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_DELIVERY_CHALLAN_DISPATCH_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_SALES_INVOICE_POSTED_CUSTOMER_SEND.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_RECEIPT_VOUCHER_PAYMENT_ACK.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_PURCHASE_REQUISITION_APPROVAL.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_RFQ_DISPATCH_AND_QUOTE_ALERT.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_SUPPLIER_QUOTE_COMPARISON_ALERT.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_PURCHASE_ORDER_APPROVAL_FLOW.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_GOODS_RECEIPT_STOCK_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_PURCHASE_INVOICE_APPROVAL_AND_PAYMENT_ACK.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_GST_GSTR1_GSTR3B_FILING_REMINDER.equals(t.getTemplateKey()) && "GST".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_GST_GSTR2B_ITC_HSN_RECON_FLOW.equals(t.getTemplateKey()) && "GST".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_GST_GSTR2B_DISCREPANCY_ALERT.equals(t.getTemplateKey()) && "GST".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_OPENING_STOCK_POSTED_NOTIFY.equals(t.getTemplateKey()) && "Inventory".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_LEAD_CREATED_ASSIGN_ALERT.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_OPPORTUNITY_WON_NOTIFY.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_TASK_FOLLOWUP_ALERT.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_OPPORTUNITY_STAGE_FOLLOWUP.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_NEW_LEAD_INSTANT_FOLLOWUP.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_HOT_LEAD_PRIORITY_ALERT.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_LEAD_CONVERTED_KICKOFF.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_INTEGRATION_SYNC_FAILURE_ALERT.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_INBOUND_CHANNEL_LEAD_INTAKE.equals(t.getTemplateKey()) && "CRM".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_INVENTORY_STOCK_RESERVATION_FLOW.equals(t.getTemplateKey()) && "Inventory".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_INVENTORY_STOCK_TRANSFER_APPROVAL.equals(t.getTemplateKey()) && "Inventory".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_INVENTORY_STOCK_ADJUSTMENT_APPROVAL.equals(t.getTemplateKey()) && "Inventory".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_INVENTORY_POSTING_AUDIT_FLOW.equals(t.getTemplateKey()) && "Inventory".equals(t.getFolderName())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_VENDOR_PAYMENT_POSTED_ACK.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_EXPENSE_REQUEST_APPROVAL_FLOW.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_EXPENSE_REQUEST_REJECTED_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_EXPENSE_APPROVED_FINANCE_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_REIMBURSEMENT_APPROVAL_AND_PAYOUT_NOTIFY.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CREDIT_NOTE_APPROVAL_FLOW.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_DEBIT_NOTE_APPROVAL_FLOW.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_JOURNAL_ENTRY_POSTED_ALERT.equals(t.getTemplateKey())));
        assertTrue(first.stream().anyMatch(t -> SystemAdminAutomationTemplateServiceImpl.KEY_MONTHLY_FINANCIAL_STATEMENT_DIGEST.equals(t.getTemplateKey())));
        assertTrue(first.stream().allMatch(t -> t.isSystemTemplate() && t.getCompanyId() == null));
        assertEquals(9L, workflowStore.values().stream().filter(w -> "Sales".equals(w.getFolderName())).count());
        assertEquals(7L, workflowStore.values().stream().filter(w -> "Purchase".equals(w.getFolderName())).count());
        assertEquals(4L, workflowStore.values().stream().filter(w -> "Expenses".equals(w.getFolderName())).count());
        assertEquals(4L, workflowStore.values().stream().filter(w -> "Account".equals(w.getFolderName())).count());
        assertTrue(workflowStore.values().stream().allMatch(w -> "system-seed".equals(w.getCreatedByUsername())));

        // Verify every seeded template graph compiles cleanly via DagCompiler
        DagCompiler compiler = new DagCompiler(new ObjectMapper());
        for (AutomationWorkflowResponse tpl : first) {
            assertDoesNotThrow(() -> compiler.compile(tpl.getDraftGraph()),
                    "Template " + tpl.getTemplateKey() + " must compile cleanly via DagCompiler");
        }

        templateService.seedBuiltInTemplatesIfMissing();
        assertEquals(48, templateService.listSystemTemplates().size());
    }

    @Test
    void testProvisionDefaultWorkflowsForNewCompany_ClonesActiveTemplatesAndPreventsDuplicates() {
        UUID newCompanyId = UUID.randomUUID();
        int firstCount = templateService.provisionDefaultWorkflowsForCompany(newCompanyId);
        assertEquals(48, firstCount);

        List<AutomationWorkflow> companyClones = workflowStore.values().stream()
                .filter(w -> newCompanyId.equals(w.getCompanyId()))
                .toList();
        assertEquals(48, companyClones.size());
        assertTrue(companyClones.stream().allMatch(w ->
                !w.isSystemTemplate()
                        && w.getSourceTemplateId() != null
                        && w.getStatus() == AutomationWorkflowStatus.ACTIVE
                        && Integer.valueOf(1).equals(w.getPublishedVersion())));
        assertEquals(48, versionStore.size());

        // Second run must be completely idempotent (0 new clones)
        int secondCount = templateService.provisionDefaultWorkflowsForCompany(newCompanyId);
        assertEquals(0, secondCount);
    }

    @Test
    void testSyncAllCompanies_IdempotentAcrossMultipleCompanies() {
        UUID comp1 = UUID.randomUUID();
        UUID comp2 = UUID.randomUUID();
        ssoCompanyIds.addAll(List.of(comp1, comp2));

        // Pre-seed a manual workflow on comp1 with the exact same name as one default template
        AutomationWorkflow existingManual = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(comp1)
                .name("ERP Quotation Approval & PI Flow")
                .status(AutomationWorkflowStatus.DRAFT)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .draftGraph("{\"nodes\":[],\"edges\":[]}")
                .isSystemTemplate(false)
                .build();
        existingManual.setIsDeleted(false);
        workflowStore.put(existingManual.getId(), existingManual);

        SystemTemplateSyncResultResponse firstSync = templateService.syncAllCompanies();
        assertEquals(48, firstSync.getTemplatesEvaluated());
        assertEquals(2, firstSync.getCompaniesTargeted());
        assertEquals(96, firstSync.getWorkflowsProvisioned());
        assertEquals(0, firstSync.getFailedCompanies());

        // Verify safe name disambiguation avoided collision on comp1
        assertTrue(workflowStore.values().stream().anyMatch(w ->
                comp1.equals(w.getCompanyId())
                        && "ERP Quotation Approval & PI Flow (System Default)".equals(w.getName())
                        && SystemAdminAutomationTemplateServiceImpl.KEY_QUOTATION_APPROVAL_FLOW.equals(w.getTemplateKey())));

        // Second sync skips all existing cloned workflows
        SystemTemplateSyncResultResponse secondSync = templateService.syncAllCompanies();
        assertEquals(2, secondSync.getCompaniesTargeted());
        assertEquals(0, secondSync.getWorkflowsProvisioned());
        assertEquals(96, secondSync.getSkippedExisting());
    }

    @Test
    void testCreateUpdateAndMoveTemplateFolderName_PreservedOnSync() {
        UUID comp = UUID.randomUUID();
        ssoCompanyIds.add(comp);

        SystemAdminTemplateRequest createReq = SystemAdminTemplateRequest.builder()
                .name("Custom Ledger Audit")
                .templateKey("CUSTOM_LEDGER_AUDIT")
                .folderName("General")
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .triggerConfig("{\"eventName\":\"JOURNAL_ENTRY_POSTED\"}")
                .draftGraph("{\"nodes\":[{\"id\":\"t1\",\"type\":\"trigger:event\",\"configuration\":{\"eventType\":\"JOURNAL_ENTRY_POSTED\"}}],\"edges\":[]}")
                .isActive(true)
                .build();

        AutomationWorkflowResponse created = templateService.createSystemTemplate(createReq, UUID.randomUUID(), "sysadmin");
        assertEquals("General", created.getFolderName());

        AutomationWorkflowResponse moved = templateService.updateSystemTemplate(
                created.getId(),
                SystemAdminTemplateRequest.builder().folderName("Account").build(),
                UUID.randomUUID(),
                "sysadmin"
        );
        assertEquals("Account", moved.getFolderName());

        int provisioned = templateService.provisionDefaultWorkflowsForCompany(comp);
        assertEquals(49, provisioned);
        assertTrue(workflowStore.values().stream().anyMatch(w ->
                comp.equals(w.getCompanyId())
                        && "CUSTOM_LEDGER_AUDIT".equals(w.getTemplateKey())
                        && "Account".equals(w.getFolderName())));
    }

    @Test
    void testCreateUpdateToggleDeleteSystemTemplateAndKeyUniqueness() {
        UUID adminId = UUID.randomUUID();
        AutomationWorkflowResponse created = templateService.createSystemTemplate(
                SystemAdminTemplateRequest.builder()
                        .name("Custom Sales Alert")
                        .templateKey("CUSTOM_SALES_ALERT")
                        .description("Global sales notification template")
                        .triggerType(AutomationTriggerType.ERP_EVENT)
                        .draftGraph("{\"nodes\":[{\"id\":\"t1\",\"data\":{\"nodeType\":\"trigger:event\"}}],\"edges\":[]}")
                        .isActive(true)
                        .build(),
                adminId,
                "super_admin"
        );
        assertTrue(created.isSystemTemplate());
        assertEquals("CUSTOM_SALES_ALERT", created.getTemplateKey());
        assertEquals(AutomationWorkflowStatus.ACTIVE, created.getStatus());

        assertThrows(WorkflowValidationException.class, () -> templateService.createSystemTemplate(
                SystemAdminTemplateRequest.builder()
                        .name("Duplicate Key")
                        .templateKey("custom_sales_alert")
                        .build(),
                adminId,
                "super_admin"
        ));

        AutomationWorkflowResponse toggled = templateService.toggleSystemTemplateActive(created.getId(), adminId, "super_admin");
        assertEquals(AutomationWorkflowStatus.INACTIVE, toggled.getStatus());

        AutomationWorkflowResponse updated = templateService.updateSystemTemplate(
                created.getId(),
                SystemAdminTemplateRequest.builder()
                        .description("Updated description")
                        .isActive(true)
                        .build(),
                adminId,
                "super_admin"
        );
        assertEquals("Updated description", updated.getDescription());
        assertEquals(AutomationWorkflowStatus.ACTIVE, updated.getStatus());

        templateService.deleteSystemTemplate(created.getId(), adminId, "super_admin");
        assertFalse(workflowRepository.findByIdAndIsSystemTemplateTrueAndIsDeletedFalse(created.getId()).isPresent());
    }

    @Test
    void testFolderCrudHierarchyRenamePropagationAndSafeDelete() {
        UUID adminId = UUID.randomUUID();
        List<SystemAdminTemplateFolderResponse> initialFolders = templateService.listTemplateFolders();
        assertTrue(initialFolders.size() >= 6);
        SystemAdminTemplateFolderResponse salesFolder = initialFolders.stream()
                .filter(f -> "Sales".equals(f.getName()))
                .findFirst()
                .orElseThrow();

        // Create nested child folder under Sales
        SystemAdminTemplateFolderResponse childFolder = templateService.createTemplateFolder(
                SystemAdminTemplateFolderRequest.builder()
                        .name("Sales Approvals")
                        .parentFolderId(salesFolder.getId())
                        .build(),
                adminId,
                "super_admin"
        );
        assertEquals(salesFolder.getId(), childFolder.getParentFolderId());
        assertEquals("Sales / Sales Approvals", childFolder.getFullPath());

        // Create grandchild folder for cycle-prevention check
        SystemAdminTemplateFolderResponse grandChildFolder = templateService.createTemplateFolder(
                SystemAdminTemplateFolderRequest.builder()
                        .name("Tier 2")
                        .parentFolderId(childFolder.getId())
                        .build(),
                adminId,
                "super_admin"
        );

        // Tree endpoint nests child & grandchild properly
        List<SystemAdminTemplateFolderResponse> tree = templateService.getTemplateFolderTree();
        SystemAdminTemplateFolderResponse salesNode = tree.stream()
                .filter(f -> salesFolder.getId().equals(f.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, salesNode.getChildren().size());
        assertEquals(1, salesNode.getChildren().get(0).getChildren().size());

        // Prevent hierarchy cycle (cannot move childFolder under grandChildFolder)
        assertThrows(WorkflowValidationException.class, () -> templateService.updateTemplateFolder(
                childFolder.getId(),
                SystemAdminTemplateFolderRequest.builder()
                        .name("Sales Approvals")
                        .parentFolderId(grandChildFolder.getId())
                        .build(),
                adminId,
                "super_admin"
        ));

        // Create template inside childFolder
        AutomationWorkflowResponse tpl = templateService.createSystemTemplate(
                SystemAdminTemplateRequest.builder()
                        .name("Nested Sales Approval")
                        .templateKey("NESTED_SALES_APPROVAL")
                        .folderId(childFolder.getId())
                        .build(),
                adminId,
                "super_admin"
        );
        assertEquals(childFolder.getId(), tpl.getFolderId());
        assertEquals("Sales Approvals", tpl.getFolderName());

        // Rename childFolder -> propagates folderName to template
        SystemAdminTemplateFolderResponse renamed = templateService.updateTemplateFolder(
                childFolder.getId(),
                SystemAdminTemplateFolderRequest.builder()
                        .name("Sales Escalations")
                        .parentFolderId(salesFolder.getId())
                        .build(),
                adminId,
                "super_admin"
        );
        assertEquals("Sales Escalations", renamed.getName());
        assertEquals("Sales / Sales Escalations", renamed.getFullPath());
        AutomationWorkflowResponse reloadedTpl = templateService.getSystemTemplate(tpl.getId());
        assertEquals("Sales Escalations", reloadedTpl.getFolderName());

        // Protect built-in system folder from deletion
        assertThrows(WorkflowValidationException.class, () ->
                templateService.deleteTemplateFolder(salesFolder.getId(), null, adminId, "super_admin"));

        // Delete custom folder -> reassigns template to parent ("Sales") and promotes grandchild to Sales
        templateService.deleteTemplateFolder(childFolder.getId(), null, adminId, "super_admin");
        AutomationWorkflowResponse reassignedTpl = templateService.getSystemTemplate(tpl.getId());
        assertEquals(salesFolder.getId(), reassignedTpl.getFolderId());
        assertEquals("Sales", reassignedTpl.getFolderName());
        AutomationTemplateFolder promotedGrandChild = folderRepository.findByIdAndIsDeletedFalse(grandChildFolder.getId()).orElseThrow();
        assertEquals(salesFolder.getId(), promotedGrandChild.getParentFolderId());
    }

    @Test
    void syncAllCompanies_propagatesFolderNameWithoutOverwritingCustomGraph() {
        UUID companyId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        AutomationWorkflowResponse tpl = templateService.createSystemTemplate(
                SystemAdminTemplateRequest.builder()
                        .name("GST Monthly Filing Reminder")
                        .templateKey("SYNC_FOLDER_PROP_TEST")
                        .folderName("General")
                        .build(),
                adminId,
                "super_admin"
        );

        // Initial provision to company
        int firstProvisioned = templateService.provisionDefaultWorkflowsForCompany(companyId);
        assertTrue(firstProvisioned >= 1);

        AutomationWorkflow companyWf = workflowRepository
                .findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(companyId, "SYNC_FOLDER_PROP_TEST")
                .orElseThrow();
        // Simulate company user customizing the workflow name/graph
        companyWf.setName("Custom GST Reminder");
        companyWf.setDraftGraph("{\"nodes\":[{\"id\":\"custom-node\"}],\"edges\":[]}");
        companyWf.setUpdatedByUsername("company-admin");
        workflowRepository.save(companyWf);

        // Admin moves template into "GST" folder
        templateService.updateSystemTemplate(
                tpl.getId(),
                SystemAdminTemplateRequest.builder()
                        .name("GST Monthly Filing Reminder")
                        .folderName("GST")
                        .build(),
                adminId,
                "super_admin"
        );

        // Sync to all companies with overwriteExisting=false
        SystemTemplateSyncResultResponse syncRes = templateService.syncAllCompanies(false);
        assertTrue(syncRes.getWorkflowsProvisioned() >= 1);

        AutomationWorkflow syncedWf = workflowRepository
                .findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(companyId, "SYNC_FOLDER_PROP_TEST")
                .orElseThrow();
        assertEquals("GST", syncedWf.getFolderName());
        assertEquals("Custom GST Reminder", syncedWf.getName());
        assertEquals("{\"nodes\":[{\"id\":\"custom-node\"}],\"edges\":[]}", syncedWf.getDraftGraph());
    }

    @Test
    void seedBuiltInManufacturingTemplates_compileAndProvisionToCompany() {
        templateService.seedBuiltInTemplatesIfMissing();
        List<AutomationWorkflowResponse> templates = templateService.listSystemTemplates();

        List<String> expectedKeys = List.of(
                SystemAdminAutomationTemplateServiceImpl.KEY_MFG_PRODUCTION_ORDER_APPROVAL_AND_NOTIFY,
                SystemAdminAutomationTemplateServiceImpl.KEY_MFG_BOM_APPROVED_NOTIFY,
                SystemAdminAutomationTemplateServiceImpl.KEY_MFG_MATERIAL_CONSUMPTION_ALERT,
                SystemAdminAutomationTemplateServiceImpl.KEY_MFG_BATCH_QUALITY_HOLD_ALERT,
                SystemAdminAutomationTemplateServiceImpl.KEY_MFG_JOB_CARD_AND_WIP_COMPLETION_NOTIFY
        );

        com.erp.workflow.automation.compiler.DagCompiler compiler =
                new com.erp.workflow.automation.compiler.DagCompiler(new com.fasterxml.jackson.databind.ObjectMapper());

        for (String key : expectedKeys) {
            AutomationWorkflowResponse tpl = templates.stream()
                    .filter(t -> key.equals(t.getTemplateKey()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Missing seeded Manufacturing template: " + key));
            assertEquals("Manufacturing", tpl.getFolderName());
            assertEquals(com.erp.workflow.automation.enums.AutomationWorkflowStatus.ACTIVE, tpl.getStatus());
            assertNotNull(compiler.compile(tpl.getDraftGraph()));
        }

        UUID companyId = UUID.randomUUID();
        int provisioned = templateService.provisionDefaultWorkflowsForCompany(companyId);
        assertTrue(provisioned >= expectedKeys.size());
    }

    @Test
    void seedBuiltInCrmLeadToAccountAndContactTemplate_compilesCleanly() {
        templateService.seedBuiltInTemplatesIfMissing();
        AutomationWorkflowResponse tpl = templateService.listSystemTemplates().stream()
                .filter(t -> SystemAdminAutomationTemplateServiceImpl.KEY_CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT.equals(t.getTemplateKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("CRM", tpl.getFolderName());
        assertEquals(com.erp.workflow.automation.enums.AutomationWorkflowStatus.ACTIVE, tpl.getStatus());

        com.erp.workflow.automation.compiler.DagCompiler compiler =
                new com.erp.workflow.automation.compiler.DagCompiler(new com.fasterxml.jackson.databind.ObjectMapper());
        assertNotNull(compiler.compile(tpl.getDraftGraph()));
    }

    @Test
    void seedBuiltInHrAndPayrollTemplates_compileCleanlyAndProvisionIdempotently() {
        // Pre-populate non-empty DB with an existing custom template & folder before startup seed
        templateService.createSystemTemplate(
                SystemAdminTemplateRequest.builder()
                        .name("Preexisting Legacy Template")
                        .templateKey("PREEXISTING_LEGACY_TPL")
                        .folderName("Sales")
                        .build(),
                UUID.randomUUID(),
                "super_admin"
        );

        templateService.onApplicationReady();
        List<AutomationWorkflowResponse> templates = templateService.listSystemTemplates();

        List<String> expectedKeys = List.of(
                SystemAdminAutomationTemplateServiceImpl.KEY_HR_LEAVE_REQUESTED,
                SystemAdminAutomationTemplateServiceImpl.KEY_HR_LEAVE_DECISION_RECORDED,
                SystemAdminAutomationTemplateServiceImpl.KEY_HR_ATTENDANCE_ANOMALY_DETECTED,
                SystemAdminAutomationTemplateServiceImpl.KEY_HR_PAYROLL_CALCULATED,
                SystemAdminAutomationTemplateServiceImpl.KEY_HR_PAYROLL_FINALIZED
        );

        com.erp.workflow.automation.compiler.DagCompiler compiler =
                new com.erp.workflow.automation.compiler.DagCompiler(new com.fasterxml.jackson.databind.ObjectMapper());

        for (String key : expectedKeys) {
            AutomationWorkflowResponse tpl = templates.stream()
                    .filter(t -> key.equals(t.getTemplateKey()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Missing seeded HR & Payroll template: " + key));
            assertEquals("HR & Payroll", tpl.getFolderName());
            assertEquals(com.erp.workflow.automation.enums.AutomationWorkflowStatus.ACTIVE, tpl.getStatus());
            assertNotNull(compiler.compile(tpl.getDraftGraph()));
        }

        List<SystemAdminTemplateFolderResponse> folders = templateService.listTemplateFolders();
        SystemAdminTemplateFolderResponse hrFolder = folders.stream()
                .filter(f -> "HR & Payroll".equals(f.getName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing HR & Payroll folder in listTemplateFolders()"));
        assertTrue(hrFolder.getTemplateCount() >= 5);

        UUID companyId = UUID.randomUUID();
        int firstProvisioned = templateService.provisionDefaultWorkflowsForCompany(companyId);
        assertTrue(firstProvisioned >= expectedKeys.size());
        int secondProvisioned = templateService.provisionDefaultWorkflowsForCompany(companyId);
        assertEquals(0, secondProvisioned);
    }
}
