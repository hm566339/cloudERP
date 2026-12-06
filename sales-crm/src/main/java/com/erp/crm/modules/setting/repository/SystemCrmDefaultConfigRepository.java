package com.erp.crm.modules.setting.repository;

import com.erp.crm.modules.setting.entity.SystemCrmDefaultConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SystemCrmDefaultConfigRepository extends JpaRepository<SystemCrmDefaultConfig, UUID> {

    Optional<SystemCrmDefaultConfig> findByConfigKey(String configKey);
}
