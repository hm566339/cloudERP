package com.erp.workflow.automation.service;

import com.erp.workflow.automation.dto.request.SystemAdminTemplateFolderRequest;
import com.erp.workflow.automation.dto.request.SystemAdminTemplateRequest;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.SystemAdminTemplateFolderResponse;
import com.erp.workflow.automation.dto.response.SystemTemplateSyncResultResponse;

import java.util.List;
import java.util.UUID;

public interface SystemAdminAutomationTemplateService {

    List<AutomationWorkflowResponse> listSystemTemplates();

    AutomationWorkflowResponse getSystemTemplate(UUID id);

    AutomationWorkflowResponse createSystemTemplate(SystemAdminTemplateRequest request, UUID userId, String username);

    AutomationWorkflowResponse updateSystemTemplate(UUID id, SystemAdminTemplateRequest request, UUID userId, String username);

    AutomationWorkflowResponse toggleSystemTemplateActive(UUID id, UUID userId, String username);

    void deleteSystemTemplate(UUID id, UUID userId, String username);

    int provisionDefaultWorkflowsForCompany(UUID companyId);

    SystemTemplateSyncResultResponse syncAllCompanies();

    default SystemTemplateSyncResultResponse syncAllCompanies(boolean overwriteExisting) {
        return syncAllCompanies();
    }

    void seedBuiltInTemplatesIfMissing();

    List<SystemAdminTemplateFolderResponse> listTemplateFolders();

    List<SystemAdminTemplateFolderResponse> getTemplateFolderTree();

    SystemAdminTemplateFolderResponse createTemplateFolder(SystemAdminTemplateFolderRequest request, UUID userId, String username);

    SystemAdminTemplateFolderResponse updateTemplateFolder(UUID folderId, SystemAdminTemplateFolderRequest request, UUID userId, String username);

    void deleteTemplateFolder(UUID folderId, UUID reassignFolderId, UUID userId, String username);
}
