package com.mark2.hrms.employee.repository;

import com.mark2.hrms.employee.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeRepository extends JpaRepository<Employee, UUID> {
    Page<Employee> findAllByCompanyIdAndIsDeletedFalse(UUID companyId, Pageable pageable);
    List<Employee> findAllByCompanyIdAndIsDeletedFalse(UUID companyId);
    List<Employee> findByCompanyIdAndIdInAndIsDeletedFalse(UUID companyId, Collection<UUID> ids);
    Optional<Employee> findByIdAndCompanyIdAndIsDeletedFalse(UUID id, UUID companyId);
    Optional<Employee> findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(UUID companyId, UUID authUserId);
    Optional<Employee> findFirstByCompanyIdAndWorkEmailIgnoreCaseAndIsDeletedFalse(UUID companyId, String workEmail);
    boolean existsByCompanyIdAndEmployeeCodeAndIsDeletedFalse(UUID companyId, String employeeCode);
}
