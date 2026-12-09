package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.entity.AutomationFolder;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.repository.AutomationFolderRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.service.AutomationFolderService;
import com.erp.workflow.exception.WorkflowValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationFolderServiceImpl implements AutomationFolderService {

    public static final List<String> CORE_FOLDERS = List.of(
            "Sales", "Purchase", "Expenses", "Account", "GST", "Inventory", "Manufacturing", "CRM", "HR & Payroll", "General");

    private final AutomationFolderRepository folderRepository;
    private final AutomationWorkflowRepository workflowRepository;

    @Autowired(required = false)
    private AutomationSecurityService securityService;

    public void setSecurityService(AutomationSecurityService securityService) {
        this.securityService = securityService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listFolders(UUID companyId) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        Set<String> result = new LinkedHashSet<>(CORE_FOLDERS);
        List<AutomationFolder> custom = folderRepository.findByCompanyIdOrderByNameAsc(companyId);
        if (custom != null) {
            for (AutomationFolder f : custom) {
                if (f != null && StringUtils.hasText(f.getName())) {
                    String trimmed = f.getName().trim();
                    boolean exists = result.stream().anyMatch(c -> c.equalsIgnoreCase(trimmed));
                    if (!exists) {
                        result.add(trimmed);
                    }
                }
            }
        }
        return new ArrayList<>(result);
    }

    @Override
    @Transactional
    public String createFolder(UUID companyId, String name, UUID userId) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
        }
        if (!StringUtils.hasText(name)) {
            throw new WorkflowValidationException("Folder name is required");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 100) {
            throw new WorkflowValidationException("Folder name must not exceed 100 characters");
        }
        boolean isCore = CORE_FOLDERS.stream().anyMatch(c -> c.equalsIgnoreCase(trimmed));
        if (isCore || folderRepository.existsByCompanyIdAndNameIgnoreCase(companyId, trimmed)) {
            throw new WorkflowValidationException("Folder '" + trimmed + "' already exists in this company.");
        }

        LocalDateTime now = LocalDateTime.now();
        AutomationFolder folder = AutomationFolder.builder()
                .companyId(companyId)
                .name(trimmed)
                .createdBy(userId)
                .createdAt(now)
                .updatedAt(now)
                .build();
        folderRepository.save(folder);
        log.info("Created custom automation folder '{}' for companyId={}", trimmed, companyId);
        return trimmed;
    }

    @Override
    @Transactional
    public int deleteFolder(UUID companyId, String folderName, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
        }
        if (!StringUtils.hasText(folderName)) {
            throw new WorkflowValidationException("Folder name is required");
        }
        String trimmed = folderName.trim();
        boolean isCore = CORE_FOLDERS.stream().anyMatch(c -> c.equalsIgnoreCase(trimmed));
        if (isCore) {
            throw new WorkflowValidationException("Core system folder '" + trimmed + "' cannot be deleted.");
        }

        List<AutomationWorkflow> affected = workflowRepository
                .findByCompanyIdAndFolderNameIgnoreCaseAndIsDeletedFalse(companyId, trimmed);
        int reassigned = 0;
        LocalDateTime now = LocalDateTime.now();
        if (affected != null) {
            for (AutomationWorkflow wf : affected) {
                wf.setFolderName("General");
                wf.setUpdatedBy(userId);
                wf.setUpdatedByUsername(username);
                wf.setUpdatedAt(now);
                workflowRepository.save(wf);
                reassigned++;
            }
        }

        folderRepository.deleteByCompanyIdAndNameIgnoreCase(companyId, trimmed);
        log.info("Deleted custom automation folder '{}' for companyId={}, reassigned {} workflow(s) to General",
                trimmed, companyId, reassigned);
        return reassigned;
    }
}
