package com.erp.workflow.automation.repository;

import com.erp.workflow.automation.entity.AutomationFolder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationFolderRepository extends JpaRepository<AutomationFolder, UUID> {

    List<AutomationFolder> findByCompanyIdOrderByNameAsc(UUID companyId);

    boolean existsByCompanyIdAndNameIgnoreCase(UUID companyId, String name);

    Optional<AutomationFolder> findByCompanyIdAndNameIgnoreCase(UUID companyId, String name);

    void deleteByCompanyIdAndNameIgnoreCase(UUID companyId, String name);
}
