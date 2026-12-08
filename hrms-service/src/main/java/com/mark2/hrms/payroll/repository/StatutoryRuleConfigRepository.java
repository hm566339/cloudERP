package com.mark2.hrms.payroll.repository;

import com.mark2.hrms.payroll.entity.StatutoryRuleConfig;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StatutoryRuleConfigRepository extends JpaRepository<StatutoryRuleConfig, UUID> {
    Page<StatutoryRuleConfig> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<StatutoryRuleConfig> findAllByCompanyIdAndIsActiveTrueAndIsDeletedFalse(UUID companyId);
    Optional<StatutoryRuleConfig> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
}
