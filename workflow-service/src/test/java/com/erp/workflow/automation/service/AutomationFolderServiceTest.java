package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.CreateAutomationFolderRequest;
import com.erp.workflow.automation.dto.request.UpdateWorkflowFolderRequest;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.entity.AutomationFolder;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationFolderRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.service.impl.AutomationFolderServiceImpl;
import com.erp.workflow.automation.service.impl.AutomationWorkflowServiceImpl;
import com.erp.workflow.exception.WorkflowValidationException;
import com.erp.workflow.security.CurrentUserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationFolderServiceTest {

    private final UUID companyA = UUID.fromString("f29bed4e-9fa0-49c2-8921-a525834e99e9");
    private final UUID companyB = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private final UUID userId = UUID.randomUUID();

    private Map<UUID, AutomationFolder> folderStore;
    private Map<UUID, AutomationWorkflow> workflowStore;

    private AutomationFolderServiceImpl folderService;
    private AutomationWorkflowServiceImpl workflowService;

    @BeforeEach
    void setUp() {
        folderStore = new LinkedHashMap<>();
        workflowStore = new LinkedHashMap<>();

        AutomationFolderRepository folderRepo = (AutomationFolderRepository) Proxy.newProxyInstance(
                AutomationFolderRepository.class.getClassLoader(),
                new Class<?>[]{AutomationFolderRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationFolder f = (AutomationFolder) args[0];
                        if (f.getId() == null) f.setId(UUID.randomUUID());
                        folderStore.put(f.getId(), f);
                        return f;
                    }
                    if ("findByCompanyIdOrderByNameAsc".equals(m)) {
                        UUID cId = (UUID) args[0];
                        return folderStore.values().stream()
                                .filter(f -> cId.equals(f.getCompanyId()))
                                .sorted(Comparator.comparing(AutomationFolder::getName))
                                .toList();
                    }
                    if ("existsByCompanyIdAndNameIgnoreCase".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String name = (String) args[1];
                        return folderStore.values().stream()
                                .anyMatch(f -> cId.equals(f.getCompanyId()) && name.equalsIgnoreCase(f.getName()));
                    }
                    if ("deleteByCompanyIdAndNameIgnoreCase".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String name = (String) args[1];
                        folderStore.entrySet().removeIf(e ->
                                cId.equals(e.getValue().getCompanyId()) && name.equalsIgnoreCase(e.getValue().getName()));
                        return null;
                    }
                    return null;
                }
        );

        AutomationWorkflowRepository wfRepo = (AutomationWorkflowRepository) Proxy.newProxyInstance(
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
                    if ("findByIdAndCompanyIdAndIsDeletedFalse".equals(m)) {
                        UUID id = (UUID) args[0], cId = (UUID) args[1];
                        AutomationWorkflow w = workflowStore.get(id);
                        return (w != null && cId.equals(w.getCompanyId()) && !Boolean.TRUE.equals(w.getIsDeleted()))
                                ? Optional.of(w) : Optional.empty();
                    }
                    if ("findByCompanyIdAndFolderNameIgnoreCaseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String folder = (String) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> cId.equals(w.getCompanyId())
                                        && !Boolean.TRUE.equals(w.getIsDeleted())
                                        && w.getFolderName() != null
                                        && folder.equalsIgnoreCase(w.getFolderName()))
                                .toList();
                    }
                    return null;
                }
        );

        AutomationWorkflowVersionRepository verRepo = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (p, m, a) -> null
        );
        AutomationAuditService auditService = (AutomationAuditService) Proxy.newProxyInstance(
                AutomationAuditService.class.getClassLoader(),
                new Class<?>[]{AutomationAuditService.class},
                (p, m, a) -> null
        );

        AutomationSecurityService secService = new AutomationSecurityService(null, new ObjectMapper()) {
            @Override
            public void checkCanRead(UUID companyId) {
                enforceTenantAccess(companyId);
            }

            @Override
            public void checkCanWrite(UUID companyId) {
                enforceTenantAccess(companyId);
            }
        };

        folderService = new AutomationFolderServiceImpl(folderRepo, wfRepo);
        folderService.setSecurityService(secService);

        workflowService = new AutomationWorkflowServiceImpl(wfRepo, verRepo, auditService, new ObjectMapper());
        workflowService.setSecurityService(secService);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("Creates custom folder, moves workflow into it, and safely deletes folder reassigning workflow to General")
    void testCreateMoveAndSafeDeleteFolder() {
        CurrentUserContext.setCompanyId(companyA);

        String created = folderService.createFolder(companyA, "  purchess  ", userId);
        assertEquals("purchess", created);
        assertTrue(folderService.listFolders(companyA).contains("purchess"));

        // Case-insensitive duplicate rejected
        assertThrows(WorkflowValidationException.class,
                () -> folderService.createFolder(companyA, "PURCHESS", userId));

        // Core folder deletion rejected
        assertThrows(WorkflowValidationException.class,
                () -> folderService.deleteFolder(companyA, "Sales", userId, "owner"));

        AutomationWorkflow wf = AutomationWorkflow.builder()
                .id(UUID.randomUUID())
                .companyId(companyA)
                .name("Custom Purchase Flow")
                .status(AutomationWorkflowStatus.ACTIVE)
                .triggerType(AutomationTriggerType.ERP_EVENT)
                .draftGraph("{\"nodes\":[],\"edges\":[]}")
                .build();
        wf.setIsDeleted(false);
        workflowStore.put(wf.getId(), wf);

        AutomationWorkflowResponse moved = workflowService.updateFolder(
                wf.getId(), companyA, "purchess", userId, "owner");
        assertEquals("purchess", moved.getFolderName());

        // Deleting 'purchess' must NOT delete wf; it must reassign wf.folderName to 'General'
        int reassigned = folderService.deleteFolder(companyA, "purchess", userId, "owner");
        assertEquals(1, reassigned);
        assertFalse(folderService.listFolders(companyA).contains("purchess"));
        assertNotNull(workflowStore.get(wf.getId()));
        assertEquals("General", workflowStore.get(wf.getId()).getFolderName());
    }

    @Test
    @DisplayName("Enforces strict companyId isolation across folders and workflow folder assignments")
    void testCrossTenantFolderIsolation() {
        CurrentUserContext.setCompanyId(companyA);
        folderService.createFolder(companyA, "Kasera Custom", userId);

        assertThrows(AccessDeniedException.class, () -> folderService.listFolders(companyB));
        assertThrows(AccessDeniedException.class, () -> folderService.createFolder(companyB, "Other", userId));
        assertThrows(AccessDeniedException.class, () -> folderService.deleteFolder(companyB, "Other", userId, "owner"));

        CurrentUserContext.setCompanyId(companyB);
        assertFalse(folderService.listFolders(companyB).contains("Kasera Custom"));
    }
}
