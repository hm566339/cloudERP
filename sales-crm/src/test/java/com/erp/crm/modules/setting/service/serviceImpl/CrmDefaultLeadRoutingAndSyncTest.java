package com.erp.crm.modules.setting.service.serviceImpl;

import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.activity.repository.CrmTaskRepository;
import com.erp.crm.modules.automation.entity.CrmAutomationAction;
import com.erp.crm.modules.automation.entity.CrmAutomationExecutionLog;
import com.erp.crm.modules.automation.entity.CrmAutomationRule;
import com.erp.crm.modules.automation.entity.CrmRoundRobinPool;
import com.erp.crm.modules.automation.enums.AutomationActionType;
import com.erp.crm.modules.automation.enums.AutomationTrigger;
import com.erp.crm.modules.automation.repository.CrmAutomationActionRepository;
import com.erp.crm.modules.automation.repository.CrmAutomationExecutionLogRepository;
import com.erp.crm.modules.automation.repository.CrmAutomationRuleRepository;
import com.erp.crm.modules.automation.repository.CrmRoundRobinMemberRepository;
import com.erp.crm.modules.automation.repository.CrmRoundRobinPoolRepository;
import com.erp.crm.modules.automation.service.CrmAutomationEvaluatorService;
import com.erp.crm.modules.automation.service.RoundRobinAssignmentService;
import com.erp.crm.modules.lead.entity.CrmLead;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import com.erp.crm.modules.outbox.service.CrmOutboxService;
import com.erp.crm.modules.setting.dto.SystemCrmDefaultConfigDto;
import com.erp.crm.modules.setting.dto.SystemCrmSyncSummaryDto;
import com.erp.crm.modules.setting.entity.CrmCompanySetting;
import com.erp.crm.modules.setting.entity.CrmLeadSource;
import com.erp.crm.modules.setting.entity.CrmLeadStatus;
import com.erp.crm.modules.setting.entity.SystemCrmDefaultConfig;
import com.erp.crm.modules.setting.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmDefaultLeadRoutingAndSyncTest {

    @Mock private CrmCompanySettingRepository companySettingRepository;
    @Mock private CrmLeadStatusRepository leadStatusRepository;
    @Mock private CrmLeadSourceRepository leadSourceRepository;
    @Mock private CrmLostReasonRepository lostReasonRepository;
    @Mock private CrmTagRepository tagRepository;
    @Mock private SystemCrmDefaultConfigRepository systemDefaultConfigRepository;
    @Mock private CrmAutomationRuleRepository automationRuleRepository;
    @Mock private CrmAutomationActionRepository automationActionRepository;
    @Mock private CrmRoundRobinPoolRepository roundRobinPoolRepository;
    @Mock private CrmRoundRobinMemberRepository roundRobinMemberRepository;
    @Mock private CrmAutomationExecutionLogRepository executionLogRepository;
    @Mock private RoundRobinAssignmentService roundRobinAssignmentService;
    @Mock private CrmLeadRepository leadRepository;
    @Mock private CrmTaskRepository taskRepository;
    @Mock private CrmOutboxService outboxService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void spelRulesEvaluateInboundMarketplaceAndHotLeadConditionsAndRecordAuditLogs() {
        UUID companyId = UUID.randomUUID();
        UUID poolId = UUID.randomUUID();
        UUID rep1 = UUID.randomUUID();
        UUID newStatusId = UUID.randomUUID();
        UUID qualifiedStatusId = UUID.randomUUID();
        UUID websiteSourceId = UUID.randomUUID();

        CrmLeadSource websiteSource = CrmLeadSource.builder().id(websiteSourceId).sourceCode("WEBSITE_FORM").build();
        CrmLeadStatus newStatus = CrmLeadStatus.builder().id(newStatusId).statusCode("NEW").build();
        CrmLeadStatus qualifiedStatus = CrmLeadStatus.builder().id(qualifiedStatusId).statusCode("QUALIFIED").build();

        when(leadSourceRepository.findById(websiteSourceId)).thenReturn(Optional.of(websiteSource));
        when(leadStatusRepository.findById(newStatusId)).thenReturn(Optional.of(newStatus));
        when(leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId))
                .thenReturn(List.of(newStatus, qualifiedStatus));

        CrmRoundRobinPool pool = CrmRoundRobinPool.builder()
                .id(poolId)
                .poolCode(CrmSettingServiceImpl.DEFAULT_POOL_CODE)
                .poolName(CrmSettingServiceImpl.DEFAULT_POOL_NAME)
                .isActive(true)
                .isDefault(true)
                .build();
        pool.setCompanyId(companyId);
        when(roundRobinPoolRepository.findByCompanyIdAndPoolCodeAndIsDeletedFalse(companyId, CrmSettingServiceImpl.DEFAULT_POOL_CODE))
                .thenReturn(Optional.of(pool));
        when(roundRobinAssignmentService.getNextAssignee(companyId, poolId)).thenReturn(Optional.of(rep1));

        CrmAutomationEvaluatorService evaluator = new CrmAutomationEvaluatorService(
                automationRuleRepository,
                automationActionRepository,
                executionLogRepository,
                roundRobinAssignmentService,
                leadRepository,
                taskRepository,
                outboxService,
                objectMapper
        );
        ReflectionTestUtils.setField(evaluator, "leadSourceRepository", leadSourceRepository);
        ReflectionTestUtils.setField(evaluator, "leadStatusRepository", leadStatusRepository);
        ReflectionTestUtils.setField(evaluator, "poolRepository", roundRobinPoolRepository);

        CrmLead inboundHotLead = CrmLead.builder()
                .id(UUID.randomUUID())
                .leadSourceId(websiteSourceId)
                .leadStatusId(newStatusId)
                .leadScore(82)
                .isQualified(false)
                .build();
        inboundHotLead.setCompanyId(companyId);

        assertTrue(evaluator.evaluateCondition(
                "source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null",
                inboundHotLead));
        assertFalse(evaluator.evaluateCondition(
                "source == 'INDIAMART' || source == 'TRADEINDIA'",
                inboundHotLead));
        assertTrue(evaluator.evaluateCondition(
                "score >= 70 && status == 'NEW'",
                inboundHotLead));

        CrmLead nullSourceLead = CrmLead.builder().id(UUID.randomUUID()).leadScore(40).build();
        assertTrue(evaluator.evaluateCondition(
                "source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null",
                nullSourceLead));

        UUID rrRuleId = UUID.randomUUID();
        CrmAutomationRule rrRule = CrmAutomationRule.builder()
                .id(rrRuleId)
                .ruleCode("DEFAULT_INBOUND_LEAD_ROUND_ROBIN")
                .triggerEvent(AutomationTrigger.LEAD_CREATED)
                .entityType("LEAD")
                .filterConditionsJson("source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null")
                .isActive(true)
                .build();
        CrmAutomationAction rrAction = CrmAutomationAction.builder()
                .id(UUID.randomUUID())
                .ruleId(rrRuleId)
                .actionType(AutomationActionType.AUTO_ASSIGN_ROUND_ROBIN)
                .actionPayloadJson("{\"poolCode\":\"DEFAULT_INBOUND_SALES_POOL\"}")
                .build();

        UUID qualifyRuleId = UUID.randomUUID();
        CrmAutomationRule qualifyRule = CrmAutomationRule.builder()
                .id(qualifyRuleId)
                .ruleCode("DEFAULT_HOT_LEAD_AUTO_QUALIFY")
                .triggerEvent(AutomationTrigger.LEAD_CREATED)
                .entityType("LEAD")
                .filterConditionsJson("score >= 70 && status == 'NEW'")
                .isActive(true)
                .build();
        CrmAutomationAction qualifyAction = CrmAutomationAction.builder()
                .id(UUID.randomUUID())
                .ruleId(qualifyRuleId)
                .actionType(AutomationActionType.UPDATE_FIELD)
                .actionPayloadJson("{\"status\":\"QUALIFIED\"}")
                .build();

        when(automationRuleRepository.findByCompanyIdAndTriggerEventAndIsActiveTrueAndIsDeletedFalseOrderByExecutionOrderAsc(
                companyId, AutomationTrigger.LEAD_CREATED)).thenReturn(List.of(rrRule, qualifyRule));
        when(automationActionRepository.findByCompanyIdAndRuleIdAndIsDeletedFalseOrderByActionOrderAsc(companyId, rrRuleId))
                .thenReturn(List.of(rrAction));
        when(automationActionRepository.findByCompanyIdAndRuleIdAndIsDeletedFalseOrderByActionOrderAsc(companyId, qualifyRuleId))
                .thenReturn(List.of(qualifyAction));

        evaluator.evaluateAndExecute(companyId, AutomationTrigger.LEAD_CREATED, inboundHotLead, inboundHotLead.getId(), "LEAD");

        assertEquals(rep1, inboundHotLead.getOwnerUserId());
        assertEquals(qualifiedStatusId, inboundHotLead.getLeadStatusId());
        assertTrue(Boolean.TRUE.equals(inboundHotLead.getIsQualified()));
        verify(executionLogRepository, times(2)).save(any(CrmAutomationExecutionLog.class));
    }

    @Test
    void syncGlobalDefaultsIsIdempotentAndSkipsTaskAndActivityRules() {
        UUID companyId = UUID.randomUUID();

        CrmSettingServiceImpl service = new CrmSettingServiceImpl(
                companySettingRepository,
                leadStatusRepository,
                leadSourceRepository,
                lostReasonRepository,
                tagRepository
        );
        ReflectionTestUtils.setField(service, "systemDefaultConfigRepository", systemDefaultConfigRepository);
        ReflectionTestUtils.setField(service, "automationRuleRepository", automationRuleRepository);
        ReflectionTestUtils.setField(service, "automationActionRepository", automationActionRepository);
        ReflectionTestUtils.setField(service, "roundRobinPoolRepository", roundRobinPoolRepository);
        ReflectionTestUtils.setField(service, "roundRobinMemberRepository", roundRobinMemberRepository);
        ReflectionTestUtils.setField(service, "objectMapper", objectMapper);

        when(companySettingRepository.findDistinctActiveCompanyIds()).thenReturn(List.of(companyId));
        when(leadStatusRepository.findAll()).thenReturn(List.of());
        when(leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId))
                .thenReturn(List.of(CrmLeadStatus.builder().id(UUID.randomUUID()).statusCode("NEW").build()));
        when(leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId))
                .thenReturn(List.of(CrmLeadSource.builder().id(UUID.randomUUID()).sourceCode("DIRECT").build()));
        when(companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId))
                .thenReturn(Optional.of(CrmCompanySetting.builder().defaultLeadSourceId(UUID.randomUUID()).build()));

        when(systemDefaultConfigRepository.findByConfigKey(SystemCrmDefaultConfig.GLOBAL_KEY))
                .thenReturn(Optional.empty());
        when(systemDefaultConfigRepository.save(any(SystemCrmDefaultConfig.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<CrmRoundRobinPool> storedPools = new ArrayList<>();
        when(roundRobinPoolRepository.findByCompanyIdAndPoolCodeAndIsDeletedFalse(companyId, CrmSettingServiceImpl.DEFAULT_POOL_CODE))
                .thenAnswer(inv -> storedPools.stream().findFirst());
        when(roundRobinPoolRepository.save(any(CrmRoundRobinPool.class))).thenAnswer(inv -> {
            CrmRoundRobinPool p = inv.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            storedPools.add(p);
            return p;
        });
        when(roundRobinMemberRepository.findByCompanyIdAndPoolIdAndIsActiveTrueAndIsDeletedFalse(any(), any()))
                .thenReturn(List.of());

        List<CrmAutomationRule> storedRules = new ArrayList<>();
        when(automationRuleRepository.findByCompanyIdAndIsDeletedFalse(companyId))
                .thenAnswer(inv -> new ArrayList<>(storedRules));
        when(automationRuleRepository.save(any(CrmAutomationRule.class))).thenAnswer(inv -> {
            CrmAutomationRule r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            storedRules.add(r);
            return r;
        });
        when(automationActionRepository.save(any(CrmAutomationAction.class))).thenAnswer(inv -> inv.getArgument(0));

        SystemCrmDefaultConfigDto dto = service.getSystemDefaults();
        assertNotNull(dto.getDefaultRoundRobinPool());
        assertEquals("Default Inbound Sales Pool", dto.getDefaultRoundRobinPool().getPoolName());
        assertEquals(3, dto.getStarterTemplates().size());
        assertTrue(dto.getStarterTemplates().stream()
                .noneMatch(t -> "CREATE_TASK".equals(t.getActionType()) || "LOG_ACTIVITY".equals(t.getActionType())));

        // First sync seeds 1 pool and 3 lead-routing rules
        SystemCrmSyncSummaryDto firstSync = service.syncGlobalDefaultsToAllCompanies();
        assertEquals(1, firstSync.getSyncedCompaniesCount());
        assertEquals(3, firstSync.getRulesSeededCount());
        assertEquals(1, storedPools.size());
        assertEquals(3, storedRules.size());
        assertTrue(storedPools.get(0).getIsDefault());
        assertTrue(storedPools.get(0).getIsSystemDefault());
        assertTrue(storedRules.stream().allMatch(r -> Boolean.TRUE.equals(r.getIsSystemDefault())));

        // Second sync is completely idempotent: 0 duplicate rules or pools
        SystemCrmSyncSummaryDto secondSync = service.syncGlobalDefaultsToAllCompanies();
        assertEquals(1, secondSync.getSyncedCompaniesCount());
        assertEquals(0, secondSync.getRulesSeededCount());
        assertEquals(1, storedPools.size());
        assertEquals(3, storedRules.size());
    }

    @Test
    void updateCompanySettingValidatesRangesAndSyncPreservesCustomizedTenantValues() {
        UUID companyId = UUID.randomUUID();
        CrmSettingServiceImpl service = new CrmSettingServiceImpl(
                companySettingRepository,
                leadStatusRepository,
                leadSourceRepository,
                lostReasonRepository,
                tagRepository
        );
        ReflectionTestUtils.setField(service, "systemDefaultConfigRepository", systemDefaultConfigRepository);
        ReflectionTestUtils.setField(service, "objectMapper", objectMapper);

        CrmCompanySetting existing = CrmCompanySetting.builder()
                .defaultLeadSourceId(UUID.randomUUID())
                .quotationValidityDays(45)
                .hotLeadScoreThreshold(85)
                .taxDisplayMode("INCLUSIVE")
                .build();
        existing.setCompanyId(companyId);

        when(leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId))
                .thenReturn(List.of(CrmLeadStatus.builder().id(UUID.randomUUID()).statusCode("NEW").build()));
        when(leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId))
                .thenReturn(List.of(CrmLeadSource.builder().id(UUID.randomUUID()).sourceCode("DIRECT").build()));
        when(companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId))
                .thenReturn(Optional.of(existing));
        when(companySettingRepository.findDistinctActiveCompanyIds()).thenReturn(List.of(companyId));
        when(systemDefaultConfigRepository.findByConfigKey(SystemCrmDefaultConfig.GLOBAL_KEY))
                .thenReturn(Optional.empty());
        when(systemDefaultConfigRepository.save(any(SystemCrmDefaultConfig.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(companySettingRepository.save(any(CrmCompanySetting.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CurrentUserContext.setCompanyId(companyId);
        try {
            // Validation range checks
            CrmCompanySetting invalidScore = CrmCompanySetting.builder().hotLeadScoreThreshold(120).build();
            assertThrows(IllegalArgumentException.class, () -> service.updateCompanySetting(invalidScore, companyId));

            CrmCompanySetting invalidDays = CrmCompanySetting.builder().staleDealThresholdDays(0).build();
            assertThrows(IllegalArgumentException.class, () -> service.updateCompanySetting(invalidDays, companyId));

            // Valid update persists expanded operational fields scoped to companyId
            CrmCompanySetting validUpdate = CrmCompanySetting.builder()
                    .quotationValidityDays(45)
                    .taxDisplayMode("INCLUSIVE")
                    .hotLeadScoreThreshold(85)
                    .staleDealThresholdDays(14)
                    .duplicateLeadHandling("BLOCK")
                    .defaultLeadAssignmentMode("SALES_MANAGER")
                    .workingTimezone("UTC")
                    .activityReminderMinutesBefore(15)
                    .build();
            CrmCompanySetting saved = service.updateCompanySetting(validUpdate, companyId);
            assertEquals(companyId, saved.getCompanyId());
            assertEquals("INCLUSIVE", saved.getTaxDisplayMode());
            assertEquals(85, saved.getHotLeadScoreThreshold());
            assertEquals(14, saved.getStaleDealThresholdDays());
            assertEquals("BLOCK", saved.getDuplicateLeadHandling());
            assertEquals("SALES_MANAGER", saved.getDefaultLeadAssignmentMode());
            assertEquals("UTC", saved.getWorkingTimezone());
            assertEquals(15, saved.getActivityReminderMinutesBefore());

            // Sync to All Companies does not overwrite customized tenant values
            service.syncGlobalDefaultsToAllCompanies();
            assertEquals(45, existing.getQuotationValidityDays());
            assertEquals(85, existing.getHotLeadScoreThreshold());
            assertEquals("INCLUSIVE", existing.getTaxDisplayMode());
        } finally {
            CurrentUserContext.clear();
        }
    }

    @Test
    void taxonomyCrudSupportsCreateToggleAndSoftDeleteScopedByCompanyId() {
        UUID companyId = UUID.randomUUID();
        CrmSettingServiceImpl service = new CrmSettingServiceImpl(
                companySettingRepository,
                leadStatusRepository,
                leadSourceRepository,
                lostReasonRepository,
                tagRepository
        );

        UUID srcId = UUID.randomUUID();
        CrmLeadSource source = CrmLeadSource.builder().id(srcId).sourceCode("LINKEDIN_ADS").sourceName("LinkedIn Ads").isActive(true).build();
        source.setCompanyId(companyId);

        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(companyId, "LINKEDIN_ADS"))
                .thenReturn(Optional.empty());
        when(leadSourceRepository.save(any(CrmLeadSource.class))).thenAnswer(inv -> {
            CrmLeadSource s = inv.getArgument(0);
            if (s.getId() == null) s.setId(srcId);
            return s;
        });
        when(leadSourceRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, srcId))
                .thenReturn(Optional.of(source));

        UUID tagId = UUID.randomUUID();
        com.erp.crm.modules.setting.entity.CrmTag tag = com.erp.crm.modules.setting.entity.CrmTag.builder()
                .id(tagId).tagName("VIP").colorCode("#6366F1").build();
        tag.setCompanyId(companyId);
        when(tagRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, tagId)).thenReturn(Optional.of(tag));
        when(tagRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CurrentUserContext.setCompanyId(companyId);
        try {
            CrmLeadSource created = service.createLeadSource(CrmLeadSource.builder().sourceName("LinkedIn Ads").build(), companyId);
            assertEquals("LINKEDIN_ADS", created.getSourceCode());
            assertEquals(companyId, created.getCompanyId());

            CrmLeadSource toggled = service.updateLeadSource(srcId, CrmLeadSource.builder().isActive(false).build(), companyId);
            assertFalse(toggled.getIsActive());

            service.deleteLeadSource(srcId, companyId);
            assertTrue(source.getIsDeleted());

            service.deleteTag(tagId, companyId);
            assertTrue(tag.getIsDeleted());
        } finally {
            CurrentUserContext.clear();
        }
    }
}
