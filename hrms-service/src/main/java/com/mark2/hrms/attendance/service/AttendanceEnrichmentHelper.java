package com.mark2.hrms.attendance.service;

import com.mark2.hrms.attendance.dto.response.AttendancePunchResponse;
import com.mark2.hrms.attendance.dto.response.AttendanceRecordResponse;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import com.mark2.hrms.org.entity.Branch;
import com.mark2.hrms.org.repository.BranchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Batch-enriches attendance record and punch DTOs with employeeCode, employeeName,
 * branchId fallback, and branchName scoped to the active companyId without N+1 queries.
 */
@Component
@RequiredArgsConstructor
public class AttendanceEnrichmentHelper {

    private final EmployeeRepository employeeRepository;
    private final BranchRepository branchRepository;

    public AttendanceRecordResponse enrichRecord(UUID companyId, AttendanceRecordResponse item) {
        if (item != null) {
            enrichRecords(companyId, List.of(item));
        }
        return item;
    }

    public void enrichRecords(UUID companyId, List<AttendanceRecordResponse> items) {
        if (items == null || items.isEmpty() || companyId == null) return;

        Set<UUID> employeeIds = new HashSet<>();
        Set<UUID> branchIds = new HashSet<>();
        for (AttendanceRecordResponse r : items) {
            if (r.getEmployeeId() != null) employeeIds.add(r.getEmployeeId());
            if (r.getBranchId() != null) branchIds.add(r.getBranchId());
        }

        Map<UUID, Employee> empMap = fetchEmployeeMap(companyId, employeeIds);
        for (AttendanceRecordResponse r : items) {
            Employee emp = empMap.get(r.getEmployeeId());
            if (emp != null) {
                r.setEmployeeCode(emp.getEmployeeCode());
                r.setEmployeeName(buildFullName(emp));
                if (r.getBranchId() == null && emp.getBranchId() != null) {
                    r.setBranchId(emp.getBranchId());
                    branchIds.add(emp.getBranchId());
                }
            }
        }

        Map<UUID, Branch> branchMap = fetchBranchMap(companyId, branchIds);
        for (AttendanceRecordResponse r : items) {
            if (r.getBranchId() != null) {
                Branch branch = branchMap.get(r.getBranchId());
                if (branch != null) {
                    r.setBranchName(branch.getName());
                }
            }
        }
    }

    public AttendancePunchResponse enrichPunch(UUID companyId, AttendancePunchResponse item) {
        if (item != null) {
            enrichPunches(companyId, List.of(item));
        }
        return item;
    }

    public void enrichPunches(UUID companyId, List<AttendancePunchResponse> items) {
        if (items == null || items.isEmpty() || companyId == null) return;

        Set<UUID> employeeIds = new HashSet<>();
        Set<UUID> branchIds = new HashSet<>();
        for (AttendancePunchResponse p : items) {
            if (p.getEmployeeId() != null) employeeIds.add(p.getEmployeeId());
            if (p.getBranchId() != null) branchIds.add(p.getBranchId());
        }

        Map<UUID, Employee> empMap = fetchEmployeeMap(companyId, employeeIds);
        for (AttendancePunchResponse p : items) {
            Employee emp = empMap.get(p.getEmployeeId());
            if (emp != null) {
                p.setEmployeeCode(emp.getEmployeeCode());
                p.setEmployeeName(buildFullName(emp));
                if (p.getBranchId() == null && emp.getBranchId() != null) {
                    p.setBranchId(emp.getBranchId());
                    branchIds.add(emp.getBranchId());
                }
            }
        }

        Map<UUID, Branch> branchMap = fetchBranchMap(companyId, branchIds);
        for (AttendancePunchResponse p : items) {
            if (p.getBranchId() != null) {
                Branch branch = branchMap.get(p.getBranchId());
                if (branch != null) {
                    p.setBranchName(branch.getName());
                }
            }
        }
    }

    private Map<UUID, Employee> fetchEmployeeMap(UUID companyId, Collection<UUID> employeeIds) {
        if (employeeIds.isEmpty()) return Collections.emptyMap();
        Map<UUID, Employee> map = new HashMap<>();
        for (Employee emp : employeeRepository.findByCompanyIdAndIdInAndIsDeletedFalse(companyId, employeeIds)) {
            map.put(emp.getId(), emp);
        }
        return map;
    }

    private Map<UUID, Branch> fetchBranchMap(UUID companyId, Collection<UUID> branchIds) {
        if (branchIds.isEmpty()) return Collections.emptyMap();
        Map<UUID, Branch> map = new HashMap<>();
        for (Branch branch : branchRepository.findByCompanyIdAndIdInAndIsDeletedFalse(companyId, branchIds)) {
            map.put(branch.getId(), branch);
        }
        return map;
    }

    private static String buildFullName(Employee emp) {
        String first = emp.getFirstName() != null ? emp.getFirstName().trim() : "";
        String last = emp.getLastName() != null ? emp.getLastName().trim() : "";
        return (first + " " + last).trim();
    }
}
