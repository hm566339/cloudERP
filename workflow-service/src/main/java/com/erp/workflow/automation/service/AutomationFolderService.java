package com.erp.workflow.automation.service;

import java.util.List;
import java.util.UUID;

public interface AutomationFolderService {

    List<String> listFolders(UUID companyId);

    String createFolder(UUID companyId, String name, UUID userId);

    int deleteFolder(UUID companyId, String folderName, UUID userId, String username);
}
