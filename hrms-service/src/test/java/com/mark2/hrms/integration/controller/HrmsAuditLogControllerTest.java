package com.mark2.hrms.integration.controller;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.integration.dto.response.HrmsAuditLogResponse;
import com.mark2.hrms.integration.entity.HrmsAuditLog;
import com.mark2.hrms.integration.mapper.HrmsAuditLogMapper;
import com.mark2.hrms.integration.repository.HrmsAuditLogRepository;
import com.mark2.hrms.integration.service.HrmsAuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HrmsAuditLogControllerTest {

    @Mock private HrmsAuditLogRepository repository;
    @Mock private HrmsAuditLogMapper mapper;

    private HrmsAuditLogController controller;

    @BeforeEach
    void setUp() {
        controller = new HrmsAuditLogController(new HrmsAuditLogService(repository, mapper));
    }

    @AfterEach
    void tearDown() {
        CompanyContextHolder.clear();
    }

    @Test
    void auditLogsController_listsAndFetchesByIdScopedToCompany() {
        UUID companyId = UUID.randomUUID();
        UUID logId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        CompanyContextHolder.setCompanyId(companyId);

        HrmsAuditLog log = HrmsAuditLog.builder()
                .id(logId)
                .companyId(companyId)
                .moduleName("PAYROLL")
                .entityName("PAYROLL_RUN")
                .entityId(entityId)
                .actionType("FINALIZE")
                .performedAt(OffsetDateTime.now())
                .build();

        HrmsAuditLogResponse dto = new HrmsAuditLogResponse();
        dto.setId(logId);
        dto.setEntityName("PAYROLL_RUN");
        dto.setActionType("FINALIZE");

        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(log)));
        when(repository.findByIdAndCompanyId(logId, companyId)).thenReturn(Optional.of(log));
        when(mapper.toResponse(log)).thenReturn(dto);

        var listResp = controller.list(1, 10, "PAYROLL", null, "PAYROLL_RUN", entityId, null, "FINALIZE", null, null, null);
        assertThat(listResp.getBody().getData()).hasSize(1);
        assertThat(listResp.getBody().getData().get(0).getActionType()).isEqualTo("FINALIZE");

        var singleResp = controller.getById(logId);
        assertThat(singleResp.getBody().getData().getId()).isEqualTo(logId);
    }
}
