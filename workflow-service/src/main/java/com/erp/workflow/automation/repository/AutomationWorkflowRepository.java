package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationWorkflowRepository extends JpaRepository<AutomationWorkflow, UUID> {

    Optional<AutomationWorkflow> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);

    Optional<AutomationWorkflow> findByCompanyIdAndNameAndIsDeletedFalse(UUID companyId, String name);

    boolean existsByCompanyIdAndNameAndIsDeletedFalse(UUID companyId, String name);

    boolean existsByCompanyIdAndNameAndIdNotAndIsDeletedFalse(UUID companyId, String name, UUID id);

    Page<AutomationWorkflow> findByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);

    Page<AutomationWorkflow> findByCompanyIdAndStatusAndIsDeletedFalse(UUID companyId, AutomationWorkflowStatus status, Pageable pageable);

    List<AutomationWorkflow> findByCompanyIdAndStatusAndIsDeletedFalse(UUID companyId, AutomationWorkflowStatus status);

    List<AutomationWorkflow> findByCompanyIdAndTriggerTypeAndStatusAndIsDeletedFalse(UUID companyId, AutomationTriggerType triggerType, AutomationWorkflowStatus status);

    List<AutomationWorkflow> findByTriggerTypeAndStatusAndIsSystemTemplateFalseAndIsDeletedFalse(AutomationTriggerType triggerType, AutomationWorkflowStatus status);

    @Query("SELECT w FROM AutomationWorkflow w WHERE w.companyId = :companyId AND w.isDeleted = false " +
           "AND (LOWER(w.name) LIKE :pattern OR LOWER(w.description) LIKE :pattern)")
    Page<AutomationWorkflow> searchByCompanyIdAndPattern(
            @Param("companyId") UUID companyId,
            @Param("pattern") String pattern,
            Pageable pageable);

    @Query("SELECT w FROM AutomationWorkflow w WHERE w.companyId = :companyId AND w.status = :status AND w.isDeleted = false " +
           "AND (LOWER(w.name) LIKE :pattern OR LOWER(w.description) LIKE :pattern)")
    Page<AutomationWorkflow> searchByCompanyIdAndStatusAndPattern(
            @Param("companyId") UUID companyId,
            @Param("status") AutomationWorkflowStatus status,
            @Param("pattern") String pattern,
            Pageable pageable);

    @Query("SELECT w FROM AutomationWorkflow w WHERE w.companyId = :companyId AND w.isDeleted = false " +
           "AND (:status IS NULL OR w.status = :status) " +
           "AND (:search IS NULL OR LOWER(w.name) LIKE LOWER(CAST(CONCAT('%', :search, '%') AS string)) OR LOWER(w.description) LIKE LOWER(CAST(CONCAT('%', :search, '%') AS string)))")
    Page<AutomationWorkflow> searchWorkflows(
            @Param("companyId") UUID companyId,
            @Param("status") AutomationWorkflowStatus status,
            @Param("search") String search,
            Pageable pageable);

    List<AutomationWorkflow> findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc();

    List<AutomationWorkflow> findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc(AutomationWorkflowStatus status);

    Optional<AutomationWorkflow> findByIdAndIsSystemTemplateTrueAndIsDeletedFalse(UUID id);

    Optional<AutomationWorkflow> findByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse(String templateKey);

    boolean existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse(String templateKey);

    boolean existsByTemplateKeyAndIsSystemTemplateTrueAndIdNotAndIsDeletedFalse(String templateKey, UUID id);

    boolean existsByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(UUID companyId, String templateKey);

    boolean existsByCompanyIdAndSourceTemplateIdAndIsDeletedFalse(UUID companyId, UUID sourceTemplateId);

    Optional<AutomationWorkflow> findFirstByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse(UUID companyId, String templateKey);

    Optional<AutomationWorkflow> findFirstByCompanyIdAndSourceTemplateIdAndIsDeletedFalse(UUID companyId, UUID sourceTemplateId);

    @Query("SELECT DISTINCT w.companyId FROM AutomationWorkflow w WHERE w.companyId IS NOT NULL AND w.isDeleted = false")
    List<UUID> findDistinctCompanyIds();

    List<AutomationWorkflow> findByCompanyIdAndFolderNameIgnoreCaseAndIsDeletedFalse(UUID companyId, String folderName);

    List<AutomationWorkflow> findByIsSystemTemplateTrueAndFolderIdAndIsDeletedFalse(UUID folderId);

    List<AutomationWorkflow> findByIsSystemTemplateTrueAndFolderNameIgnoreCaseAndIsDeletedFalse(String folderName);
}
