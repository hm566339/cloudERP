package com.erp.crm.modules.setting.repository;

import com.erp.crm.modules.setting.entity.CrmCompanySetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CrmCompanySettingRepository extends JpaRepository<CrmCompanySetting, UUID> {
    Optional<CrmCompanySetting> findByCompanyIdAndIsDeletedFalse(UUID companyId);

    @Query("SELECT DISTINCT s.companyId FROM CrmCompanySetting s WHERE s.isDeleted = false AND s.companyId IS NOT NULL")
    List<UUID> findDistinctActiveCompanyIds();
}

