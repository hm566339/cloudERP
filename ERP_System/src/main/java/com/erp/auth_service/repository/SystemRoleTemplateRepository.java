package com.erp.auth_service.repository;

import com.erp.auth_service.model.SystemRoleTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SystemRoleTemplateRepository extends JpaRepository<SystemRoleTemplate, UUID> {

    List<SystemRoleTemplate> findAllByOrderByCreatedAtAsc();

    List<SystemRoleTemplate> findByIsActiveTrueOrderByCreatedAtAsc();

    Optional<SystemRoleTemplate> findByTemplateKeyIgnoreCase(String templateKey);

    boolean existsByTemplateKeyIgnoreCase(String templateKey);

    boolean existsByTemplateKeyIgnoreCaseAndIdNot(String templateKey, UUID id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
