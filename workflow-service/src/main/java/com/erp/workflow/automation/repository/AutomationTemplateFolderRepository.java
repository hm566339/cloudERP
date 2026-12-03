package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationTemplateFolder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationTemplateFolderRepository extends JpaRepository<AutomationTemplateFolder, UUID> {

    List<AutomationTemplateFolder> findByIsDeletedFalseOrderByDisplayOrderAscNameAsc();

    Optional<AutomationTemplateFolder> findByIdAndIsDeletedFalse(UUID id);

    List<AutomationTemplateFolder> findByParentFolderIdAndIsDeletedFalseOrderByDisplayOrderAscNameAsc(UUID parentFolderId);

    boolean existsByParentFolderIdAndNameIgnoreCaseAndIsDeletedFalse(UUID parentFolderId, String name);

    boolean existsByParentFolderIdAndNameIgnoreCaseAndIdNotAndIsDeletedFalse(UUID parentFolderId, String name, UUID id);

    Optional<AutomationTemplateFolder> findFirstByParentFolderIdIsNullAndNameIgnoreCaseAndIsDeletedFalse(String name);
}
