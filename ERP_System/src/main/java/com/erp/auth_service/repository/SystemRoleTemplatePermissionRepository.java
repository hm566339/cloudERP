package com.erp.auth_service.repository;

import com.erp.auth_service.model.SystemRoleTemplatePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SystemRoleTemplatePermissionRepository extends JpaRepository<SystemRoleTemplatePermission, UUID> {

    List<SystemRoleTemplatePermission> findBySystemRoleTemplate_Id(UUID templateId);

    void deleteBySystemRoleTemplate_Id(UUID templateId);
}
