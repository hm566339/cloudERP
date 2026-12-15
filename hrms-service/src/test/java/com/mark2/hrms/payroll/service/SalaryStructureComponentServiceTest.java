package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.payroll.dto.request.SalaryStructureComponentRequest;
import com.mark2.hrms.payroll.dto.response.SalaryStructureComponentResponse;
import com.mark2.hrms.payroll.entity.SalaryStructureComponent;
import com.mark2.hrms.payroll.mapper.SalaryStructureComponentMapper;
import com.mark2.hrms.payroll.repository.SalaryStructureComponentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SalaryStructureComponentServiceTest {

    @Mock private SalaryStructureComponentRepository repository;
    @Mock private SalaryStructureComponentMapper mapper;

    @InjectMocks
    private SalaryStructureComponentService service;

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
    void create_defaultsNullFixedAmountToZeroInPercentOfCtcMode() {
        UUID structId = UUID.randomUUID();
        UUID compId = UUID.randomUUID();
        SalaryStructureComponentRequest req = SalaryStructureComponentRequest.builder()
                .salaryStructureId(structId)
                .salaryComponentId(compId)
                .calculationMode("PERCENT_OF_CTC")
                .percentage(new BigDecimal("50.00"))
                .fixedAmount(null)
                .sortOrder(null)
                .build();

        SalaryStructureComponent mapped = SalaryStructureComponent.builder()
                .salaryStructureId(structId)
                .salaryComponentId(compId)
                .calculationMode("PERCENT_OF_CTC")
                .percentage(new BigDecimal("50.00"))
                .fixedAmount(null)
                .sortOrder(null)
                .build();

        when(mapper.toEntity(req)).thenReturn(mapped);
        when(repository.save(any(SalaryStructureComponent.class))).thenAnswer(inv -> {
            SalaryStructureComponent e = inv.getArgument(0);
            e.setId(UUID.randomUUID());
            return e;
        });
        when(mapper.toResponse(any(SalaryStructureComponent.class))).thenReturn(new SalaryStructureComponentResponse());

        service.create(req);

        ArgumentCaptor<SalaryStructureComponent> captor = ArgumentCaptor.forClass(SalaryStructureComponent.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getFixedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(captor.getValue().getPercentage()).isEqualByComparingTo(new BigDecimal("50.00"));
        assertThat(captor.getValue().getSortOrder()).isEqualTo(1);
    }

    @Test
    void update_defaultsNullPercentageToZeroInFixedMode() {
        UUID id = UUID.randomUUID();
        SalaryStructureComponentRequest req = SalaryStructureComponentRequest.builder()
                .salaryStructureId(UUID.randomUUID())
                .salaryComponentId(UUID.randomUUID())
                .calculationMode("FIXED")
                .percentage(null)
                .fixedAmount(new BigDecimal("2500.00"))
                .sortOrder(2)
                .build();

        SalaryStructureComponent existing = new SalaryStructureComponent();
        existing.setId(id);
        existing.setCompanyId(companyId);

        when(repository.findByIdAndCompanyId(id, companyId)).thenReturn(Optional.of(existing));
        doAnswer(inv -> {
            SalaryStructureComponent e = inv.getArgument(1);
            e.setCalculationMode("FIXED");
            e.setPercentage(null);
            e.setFixedAmount(new BigDecimal("2500.00"));
            e.setSortOrder(2);
            return null;
        }).when(mapper).updateEntity(req, existing);
        when(repository.save(existing)).thenReturn(existing);
        when(mapper.toResponse(existing)).thenReturn(new SalaryStructureComponentResponse());

        service.update(id, req);

        assertThat(existing.getPercentage()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(existing.getFixedAmount()).isEqualByComparingTo(new BigDecimal("2500.00"));
    }
}
