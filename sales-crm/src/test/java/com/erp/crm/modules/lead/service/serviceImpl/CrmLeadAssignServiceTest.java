package com.erp.crm.modules.lead.service.serviceImpl;

import com.erp.crm.common.exception.BusinessValidationException;
import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.automation.service.CrmAutomationEvaluatorService;
import com.erp.crm.modules.automation.service.RoundRobinAssignmentService;
import com.erp.crm.modules.lead.dto.request.LeadAssignRequest;
import com.erp.crm.modules.lead.dto.request.LeadCreateRequest;
import com.erp.crm.modules.lead.dto.response.LeadResponse;
import com.erp.crm.modules.lead.entity.CrmLead;
import com.erp.crm.modules.lead.entity.CrmLeadAssignmentHistory;
import com.erp.crm.modules.lead.mapper.LeadMapper;
import com.erp.crm.modules.lead.repository.*;
import com.erp.crm.modules.pipeline.repository.CrmOpportunityRepository;
import com.erp.crm.modules.pipeline.repository.CrmPipelineStageRepository;
import com.erp.crm.modules.pipeline.repository.CrmSalesPipelineRepository;
import com.erp.crm.modules.setting.entity.CrmCompanySetting;
import com.erp.crm.modules.setting.repository.CrmLeadSourceRepository;
import com.erp.crm.modules.setting.repository.CrmLeadStatusRepository;
import com.erp.crm.modules.setting.service.CrmSettingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmLeadAssignServiceTest {

    @Mock private CrmLeadRepository leadRepository;
    @Mock private CrmLeadProductInterestRepository productInterestRepository;
    @Mock private CrmLeadTagMappingRepository tagMappingRepository;
    @Mock private CrmLeadAssignmentHistoryRepository assignmentHistoryRepository;
    @Mock private CrmLeadMergeHistoryRepository mergeHistoryRepository;
    @Mock private CrmLeadScoreLogRepository scoreLogRepository;
    @Mock private CrmLeadStatusRepository statusRepository;
    @Mock private CrmLeadSourceRepository sourceRepository;
    @Mock private com.erp.crm.modules.account.repository.CrmAccountRepository accountRepository;
    @Mock private com.erp.crm.modules.account.repository.CrmContactRepository contactRepository;
    @Mock private CrmOpportunityRepository opportunityRepository;
    @Mock private CrmSalesPipelineRepository pipelineRepository;
    @Mock private CrmPipelineStageRepository stageRepository;
    @Mock private LeadMapper leadMapper;
    @Mock private CrmAutomationEvaluatorService automationEvaluatorService;
    @Mock private RoundRobinAssignmentService roundRobinAssignmentService;
    @Mock private CrmSettingService settingService;

    private CrmLeadServiceImpl leadService;

    @BeforeEach
    void setUp() {
        leadService = new CrmLeadServiceImpl(
                leadRepository,
                productInterestRepository,
                tagMappingRepository,
                assignmentHistoryRepository,
                mergeHistoryRepository,
                scoreLogRepository,
                statusRepository,
                sourceRepository,
                accountRepository,
                contactRepository,
                opportunityRepository,
                pipelineRepository,
                stageRepository,
                leadMapper,
                automationEvaluatorService
        );
        ReflectionTestUtils.setField(leadService, "roundRobinAssignmentService", roundRobinAssignmentService);
        ReflectionTestUtils.setField(leadService, "settingService", settingService);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clearCompanyId();
    }

    @Test
    void assignLead_directManualAssignment_setsOwnerAndRecordsManualMethod() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID leadId = UUID.randomUUID();
        UUID prevOwner = UUID.randomUUID();
        UUID targetUser = UUID.randomUUID();

        CrmLead lead = CrmLead.builder().id(leadId).ownerUserId(prevOwner).build();
        lead.setCompanyId(companyId);

        when(leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, leadId)).thenReturn(Optional.of(lead));
        when(leadRepository.save(any(CrmLead.class))).thenAnswer(inv -> inv.getArgument(0));
        when(leadMapper.toResponse(any(CrmLead.class))).thenAnswer(inv -> {
            CrmLead l = inv.getArgument(0);
            return LeadResponse.builder().id(l.getId()).ownerUserId(l.getOwnerUserId()).build();
        });

        LeadAssignRequest req = LeadAssignRequest.builder()
                .targetUserId(targetUser)
                .reason("Direct handoff")
                .build();

        LeadResponse res = leadService.assignLead(leadId, req, companyId);

        assertThat(res.getOwnerUserId()).isEqualTo(targetUser);
        ArgumentCaptor<CrmLeadAssignmentHistory> historyCaptor = ArgumentCaptor.forClass(CrmLeadAssignmentHistory.class);
        verify(assignmentHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAssignmentMethod()).isEqualTo("MANUAL");
        assertThat(historyCaptor.getValue().getToUserId()).isEqualTo(targetUser);
        verifyNoInteractions(roundRobinAssignmentService);
    }

    @Test
    void assignLead_roundRobinPool_resolvesAssigneeAndRecordsRoundRobinMethod() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID leadId = UUID.randomUUID();
        UUID poolId = UUID.randomUUID();
        UUID chosenUser = UUID.randomUUID();

        CrmLead lead = CrmLead.builder().id(leadId).build();
        lead.setCompanyId(companyId);

        when(leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, leadId)).thenReturn(Optional.of(lead));
        when(roundRobinAssignmentService.getNextAssignee(companyId, poolId)).thenReturn(Optional.of(chosenUser));
        when(leadRepository.save(any(CrmLead.class))).thenAnswer(inv -> inv.getArgument(0));
        when(leadMapper.toResponse(any(CrmLead.class))).thenAnswer(inv -> {
            CrmLead l = inv.getArgument(0);
            return LeadResponse.builder().id(l.getId()).ownerUserId(l.getOwnerUserId()).build();
        });

        LeadAssignRequest req = LeadAssignRequest.builder()
                .poolId(poolId)
                .reason("Pool distribution")
                .build();

        LeadResponse res = leadService.assignLead(leadId, req, companyId);

        assertThat(res.getOwnerUserId()).isEqualTo(chosenUser);
        ArgumentCaptor<CrmLeadAssignmentHistory> historyCaptor = ArgumentCaptor.forClass(CrmLeadAssignmentHistory.class);
        verify(assignmentHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAssignmentMethod()).isEqualTo("ROUND_ROBIN");
        assertThat(historyCaptor.getValue().getToUserId()).isEqualTo(chosenUser);
    }

    @Test
    void assignLead_roundRobinEmptyPool_throwsClearBusinessValidationException() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID leadId = UUID.randomUUID();
        UUID poolId = UUID.randomUUID();

        CrmLead lead = CrmLead.builder().id(leadId).build();
        lead.setCompanyId(companyId);

        when(leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, leadId)).thenReturn(Optional.of(lead));
        when(roundRobinAssignmentService.getNextAssignee(companyId, poolId)).thenReturn(Optional.empty());

        LeadAssignRequest req = LeadAssignRequest.builder().poolId(poolId).build();

        assertThatThrownBy(() -> leadService.assignLead(leadId, req, companyId))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessage("Selected Round-Robin pool has no active available members");

        verify(leadRepository, never()).save(any());
        verify(assignmentHistoryRepository, never()).save(any());
    }

    @Test
    void assignLead_neitherTargetUserNorPoolProvided_failsValidation() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID leadId = UUID.randomUUID();
        LeadAssignRequest req = LeadAssignRequest.builder().reason("Empty").build();

        assertThat(req.isTargetOrPoolProvided()).isFalse();
        assertThatThrownBy(() -> leadService.assignLead(leadId, req, companyId))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Either Target User ID or Round-Robin Pool ID is required");
    }

    @Test
    void createLead_roundRobinEmptyPool_fallsBackToDefaultOwnerAndRecordsDefaultOwnerHistory() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID poolId = UUID.randomUUID();
        UUID defaultOwner = UUID.randomUUID();
        UUID leadId = UUID.randomUUID();

        CrmCompanySetting setting = CrmCompanySetting.builder()
                .autoAssignLeads(true)
                .defaultRoundRobinPoolId(poolId)
                .defaultOwnerUserId(defaultOwner)
                .slaFirstResponseHours(4)
                .build();

        LeadCreateRequest req = LeadCreateRequest.builder()
                .firstName("Amit")
                .lastName("Sharma")
                .routingPoolId(poolId)
                .build();

        CrmLead mappedLead = CrmLead.builder().firstName("Amit").lastName("Sharma").build();
        when(leadMapper.toEntity(req)).thenReturn(mappedLead);
        when(settingService.getCompanySetting(companyId)).thenReturn(setting);
        when(roundRobinAssignmentService.getNextAssignee(companyId, poolId)).thenReturn(Optional.empty());
        when(leadRepository.save(any(CrmLead.class))).thenAnswer(inv -> {
            CrmLead l = inv.getArgument(0);
            l.setId(leadId);
            return l;
        });
        when(leadMapper.toResponse(any(CrmLead.class))).thenAnswer(inv -> {
            CrmLead l = inv.getArgument(0);
            return LeadResponse.builder().id(l.getId()).ownerUserId(l.getOwnerUserId()).build();
        });

        LeadResponse res = leadService.createLead(req, companyId);

        assertThat(res.getOwnerUserId()).isEqualTo(defaultOwner);
        ArgumentCaptor<CrmLeadAssignmentHistory> historyCaptor = ArgumentCaptor.forClass(CrmLeadAssignmentHistory.class);
        verify(assignmentHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getAssignmentMethod()).isEqualTo("DEFAULT_OWNER");
        assertThat(historyCaptor.getValue().getToUserId()).isEqualTo(defaultOwner);
    }
}
