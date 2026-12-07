package com.erp.auth_service.repository;

import com.erp.auth_service.model.UserManualFolder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserManualFolderRepository extends JpaRepository<UserManualFolder, UUID> {

    List<UserManualFolder> findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscNameAsc();

    List<UserManualFolder> findByCompanyIdIsNullAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc();

    List<UserManualFolder> findByCompanyIdAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc(UUID companyId);

    List<UserManualFolder> findByCompanyIdAndIsDeletedFalseOrderBySortOrderAscNameAsc(UUID companyId);

    Optional<UserManualFolder> findFirstByCompanyIdAndSourceFolderIdAndIsDeletedFalse(UUID companyId, UUID sourceFolderId);

    Optional<UserManualFolder> findFirstByCompanyIdIsNullAndSlugIgnoreCaseAndParentIdAndIsDeletedFalse(String slug, UUID parentId);

    boolean existsByParentIdAndIsDeletedFalse(UUID parentId);
}
