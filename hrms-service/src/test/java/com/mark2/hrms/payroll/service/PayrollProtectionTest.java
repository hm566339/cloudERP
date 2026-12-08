package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.enums.PayrollRunStatus;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.BusinessRuleException;
import com.mark2.hrms.payroll.dto.request.PayrollItemRequest;
import com.mark2.hrms.payroll.dto.request.PayrollRunRequest;
import com.mark2.hrms.payroll.entity.PayrollItem;
import com.mark2.hrms.payroll.entity.PayrollRun;
import com.mark2.hrms.payroll.mapper.PayrollItemMapper;
import com.mark2.hrms.payroll.mapper.PayrollRunMapper;
import com.mark2.hrms.payroll.repository.PayrollItemRepository;
import com.mark2.hrms.payroll.repository.PayrollRunRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayrollProtectionTest {

    @Mock private PayrollRunRepository payrollRunRepository;
    @Mock private PayrollRunMapper payrollRunMapper;
    @Mock private PayrollItemRepository payrollItemRepository;
    @Mock private PayrollItemMapper payrollItemMapper;

    private PayrollRunService payrollRunService;
    private PayrollItemService payrollItemService;
    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);
        payrollRunService = new PayrollRunService(payrollRunRepository, payrollRunMapper);
        payrollItemService = new PayrollItemService(payrollItemRepository, payrollRunRepository, payrollItemMapper);
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void updateApprovedPayrollRun_throwsBusinessRuleException() {
        UUID runId = UUID.randomUUID();
        PayrollRun run = PayrollRun.builder().status(PayrollRunStatus.APPROVED).build();
        run.setId(runId);
        run.setCompanyId(companyId);

        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId))
                .thenReturn(Optional.of(run));

        assertThatThrownBy(() -> payrollRunService.update(runId, new PayrollRunRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("finalized payroll run");
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void deletePaidPayrollRun_throwsBusinessRuleException() {
        UUID runId = UUID.randomUUID();
        PayrollRun run = PayrollRun.builder().status(PayrollRunStatus.PAID).build();
        run.setId(runId);
        run.setCompanyId(companyId);

        when(payrollRunRepository.findByIdAndCompanyIdAndIsDeletedFalse(runId, companyId))
                .thenReturn(Optional.of(run));

        assertThatThrownBy(() -> payrollRunService.delete(runId))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("finalized payroll run");
        verify(payrollRunRepository, never()).save(any());
    }

    @Test
    void updateFinalizedPayrollItem_throwsBusinessRuleException() {
        UUID itemId = UUID.randomUUID();
        PayrollItem item = PayrollItem.builder()
                .payrollRunId(UUID.randomUUID())
                .finalizedAt(OffsetDateTime.now())
                .build();
        item.setId(itemId);
        item.setCompanyId(companyId);

        when(payrollItemRepository.findByIdAndCompanyIdAndIsDeletedFalse(itemId, companyId))
                .thenReturn(Optional.of(item));

        assertThatThrownBy(() -> payrollItemService.update(itemId, new PayrollItemRequest()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("finalized payroll item");
        verify(payrollItemRepository, never()).save(any());
    }
}
