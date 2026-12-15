package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.payroll.dto.request.EmployeeSalaryRequest;
import com.mark2.hrms.payroll.dto.response.EmployeeSalaryResponse;
import com.mark2.hrms.payroll.entity.EmployeeSalary;
import com.mark2.hrms.payroll.mapper.EmployeeSalaryMapper;
import com.mark2.hrms.payroll.repository.EmployeeSalaryRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeSalaryServiceTest {

    @Mock private EmployeeSalaryRepository repository;
    @Mock private EmployeeSalaryMapper mapper;

    @InjectMocks
    private EmployeeSalaryService service;

    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void create_defaultsNullTdsMonthlyOverrideAndRegimeWhenOmitted() {
        UUID empId = UUID.randomUUID();
        EmployeeSalaryRequest req = EmployeeSalaryRequest.builder()
                .employeeId(empId)
                .effectiveFrom(LocalDate.of(2026, 12, 1))
                .ctcMonthly(new BigDecimal("18000.00"))
                .tdsMonthlyOverride(null)
                .tdsRegime(null)
                .pfApplicable(true)
                .esiApplicable(false)
                .ptApplicable(true)
                .lwfApplicable(false)
                .isCurrent(true)
                .build();

        EmployeeSalary mapped = new EmployeeSalary();
        mapped.setEmployeeId(empId);
        mapped.setEffectiveFrom(req.getEffectiveFrom());
        mapped.setCtcMonthly(req.getCtcMonthly());
        mapped.setTdsMonthlyOverride(null);
        mapped.setTdsRegime(null);
        mapped.setPfApplicable(true);
        mapped.setEsiApplicable(false);
        mapped.setPtApplicable(true);
        mapped.setLwfApplicable(false);
        mapped.setIsCurrent(true);

        when(mapper.toEntity(req)).thenReturn(mapped);
        when(repository.save(any(EmployeeSalary.class))).thenAnswer(inv -> {
            EmployeeSalary e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });
        when(mapper.toResponse(any(EmployeeSalary.class))).thenReturn(new EmployeeSalaryResponse());

        service.create(req);

        ArgumentCaptor<EmployeeSalary> captor = ArgumentCaptor.forClass(EmployeeSalary.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getTdsMonthlyOverride()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(captor.getValue().getTdsRegime()).isEqualTo("NEW");
        assertThat(captor.getValue().getCtcMonthly()).isEqualByComparingTo(new BigDecimal("18000.00"));
    }

    @Test
    void update_defaultsNullTdsMonthlyOverrideToZero() {
        UUID id = UUID.randomUUID();
        EmployeeSalaryRequest req = EmployeeSalaryRequest.builder()
                .employeeId(UUID.randomUUID())
                .effectiveFrom(LocalDate.of(2026, 12, 1))
                .ctcMonthly(new BigDecimal("18000.00"))
                .tdsMonthlyOverride(null)
                .build();

        EmployeeSalary existing = new EmployeeSalary();
        existing.setId(id);
        existing.setCompanyId(companyId);

        when(repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)).thenReturn(Optional.of(existing));
        doAnswer(inv -> {
            EmployeeSalary e = inv.getArgument(1);
            e.setTdsMonthlyOverride(null);
            e.setTdsRegime(null);
            e.setCtcMonthly(new BigDecimal("18000.00"));
            return null;
        }).when(mapper).updateEntity(req, existing);
        when(repository.save(existing)).thenReturn(existing);
        when(mapper.toResponse(existing)).thenReturn(new EmployeeSalaryResponse());

        service.update(id, req);

        assertThat(existing.getTdsMonthlyOverride()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(existing.getTdsRegime()).isEqualTo("NEW");
    }
}
