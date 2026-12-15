package com.mark2.hrms.org.repository;

import com.mark2.hrms.org.entity.Branch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchRepository extends JpaRepository<Branch, UUID> {
    Page<Branch> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<Branch> findAllByCompanyIdAndIsDeletedFalseAndIsActiveTrueOrderByIsHeadOfficeDescCreatedAtAsc(UUID companyId);
    List<Branch> findByCompanyIdAndIdInAndIsDeletedFalse(UUID companyId, Collection<UUID> ids);
    Optional<Branch> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    boolean existsByCompanyIdAndCodeAndIsDeletedFalse(UUID companyId, String code);
}
