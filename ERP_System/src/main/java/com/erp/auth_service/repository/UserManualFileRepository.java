package com.erp.auth_service.repository;

import com.erp.auth_service.model.UserManualFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserManualFileRepository extends JpaRepository<UserManualFile, UUID> {

    List<UserManualFile> findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscTitleAsc();

    List<UserManualFile> findByCompanyIdIsNullAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc(String status);

    List<UserManualFile> findByCompanyIdAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc(UUID companyId, String status);

    List<UserManualFile> findByCompanyIdAndIsDeletedFalseOrderBySortOrderAscTitleAsc(UUID companyId);

    Optional<UserManualFile> findFirstByCompanyIdAndSourceFileIdAndIsDeletedFalse(UUID companyId, UUID sourceFileId);

    boolean existsByFolderIdAndIsDeletedFalse(UUID folderId);
}
