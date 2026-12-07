package com.erp.auth_service.service;

import com.erp.auth_service.dto.user_manual.*;

import java.util.UUID;

public interface UserManualService {

    void seedBuiltInManualIfMissing();

    UserManualTreeResponse getPlatformTree();

    UserManualFolderDto createFolder(UserManualFolderDto request, String actorUsername);

    UserManualFolderDto updateFolder(UUID folderId, UserManualFolderDto request, String actorUsername);

    void deleteFolder(UUID folderId, boolean force);

    UserManualFileDto createFile(UserManualFileDto request, String actorUsername);

    UserManualFileDto updateFile(UUID fileId, UserManualFileDto request, String actorUsername);

    void deleteFile(UUID fileId);

    UserManualSyncResultDto syncToAllCompanies(boolean overwriteExisting);

    int provisionManualForCompany(UUID companyId);

    UserManualTreeResponse getCompanyGuideTree(UUID companyId);
}
