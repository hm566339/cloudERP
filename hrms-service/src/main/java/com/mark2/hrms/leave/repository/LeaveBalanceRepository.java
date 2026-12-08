package com.mark2.hrms.leave.repository;

import com.mark2.hrms.leave.entity.LeaveBalance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, UUID> {
    Page<LeaveBalance> findAllByCompanyId(UUID companyId, Pageable pageable);
    List<LeaveBalance> findAllByCompanyId(UUID companyId);
    Optional<LeaveBalance> findByIdAndCompanyId(UUID id, UUID companyId);
    Optional<LeaveBalance> findByCompanyIdAndEmployeeIdAndLeaveTypeIdAndYear(
            UUID companyId, UUID employeeId, UUID leaveTypeId, Integer year);
}
