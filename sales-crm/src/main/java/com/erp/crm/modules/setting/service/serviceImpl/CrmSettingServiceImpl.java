package com.erp.crm.modules.setting.service.serviceImpl;

import com.erp.crm.common.util.TenantUtils;
import com.erp.crm.modules.automation.entity.CrmAutomationAction;
import com.erp.crm.modules.automation.entity.CrmAutomationRule;
import com.erp.crm.modules.automation.entity.CrmRoundRobinMember;
import com.erp.crm.modules.automation.entity.CrmRoundRobinPool;
import com.erp.crm.modules.automation.enums.AutomationActionType;
import com.erp.crm.modules.automation.enums.AutomationTrigger;
import com.erp.crm.modules.automation.enums.RoundRobinStrategy;
import com.erp.crm.modules.automation.repository.CrmAutomationActionRepository;
import com.erp.crm.modules.automation.repository.CrmAutomationRuleRepository;
import com.erp.crm.modules.automation.repository.CrmRoundRobinMemberRepository;
import com.erp.crm.modules.automation.repository.CrmRoundRobinPoolRepository;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import com.erp.crm.modules.pipeline.service.CrmPipelineService;
import com.erp.crm.modules.setting.dto.SystemCrmDefaultConfigDto;
import com.erp.crm.modules.setting.dto.SystemCrmSyncSummaryDto;
import com.erp.crm.modules.setting.entity.*;
import com.erp.crm.modules.setting.enums.LeadStatusCategory;
import com.erp.crm.modules.setting.repository.*;
import com.erp.crm.modules.setting.service.CrmSettingService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CrmSettingServiceImpl implements CrmSettingService {

    private final CrmCompanySettingRepository companySettingRepository;
    private final CrmLeadStatusRepository leadStatusRepository;
    private final CrmLeadSourceRepository leadSourceRepository;
    private final CrmLostReasonRepository lostReasonRepository;
    private final CrmTagRepository tagRepository;

    @Autowired(required = false)
    private SystemCrmDefaultConfigRepository systemDefaultConfigRepository;

    @Autowired(required = false)
    private CrmAutomationRuleRepository automationRuleRepository;

    @Autowired(required = false)
    private CrmAutomationActionRepository automationActionRepository;

    @Autowired(required = false)
    private CrmRoundRobinPoolRepository roundRobinPoolRepository;

    @Autowired(required = false)
    private CrmRoundRobinMemberRepository roundRobinMemberRepository;

    public static final String DEFAULT_POOL_CODE = "DEFAULT_INBOUND_SALES_POOL";
    public static final String DEFAULT_POOL_NAME = "Default Inbound Sales Pool";

    @Autowired(required = false)
    private ObjectMapper objectMapper;

    @Autowired(required = false)
    private CrmLeadRepository leadRepository;

    @Autowired(required = false)
    private TenantIntegrationEntityRepository tenantIntegrationRepository;

    @Autowired(required = false)
    private CrmPipelineService pipelineService;

    @Override
    public void ensureTenantDefaultsInitialized(UUID companyId) {
        ensureTenantDefaultsInitializedInternal(companyId, true);
    }

    private int ensureTenantDefaultsInitializedInternal(UUID companyId, boolean seedRules) {
        if (companyId == null) {
            return 0;
        }
        List<CrmLeadStatus> statuses = leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        if (statuses.isEmpty()) {
            seedDefaultLeadStatuses(companyId);
        }
        List<CrmLeadSource> sources = leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        if (sources.isEmpty()) {
            sources = seedDefaultLeadSources(companyId);
        }
        UUID directSourceId = sources.stream()
                .filter(s -> "DIRECT".equalsIgnoreCase(s.getSourceCode()))
                .map(CrmLeadSource::getId)
                .findFirst()
                .orElse(sources.isEmpty() ? null : sources.get(0).getId());

        SystemCrmDefaultConfig globalDefaults = loadOrCreateGlobalConfig();

        CrmRoundRobinPool defaultPool = ensureDefaultRoundRobinPoolInitialized(companyId);

        companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId)
                .ifPresentOrElse(existing -> {
                    boolean changed = false;
                    if (existing.getDefaultLeadSourceId() == null && directSourceId != null) {
                        existing.setDefaultLeadSourceId(directSourceId);
                        changed = true;
                    }
                    if (existing.getDefaultRoundRobinPoolId() == null && defaultPool != null) {
                        existing.setDefaultRoundRobinPoolId(defaultPool.getId());
                        changed = true;
                    }
                    if (changed) {
                        companySettingRepository.save(existing);
                    }
                }, () -> {
                    CrmCompanySetting setting = CrmCompanySetting.builder()
                            .defaultLeadSourceId(directSourceId)
                            .defaultRoundRobinPoolId(defaultPool != null ? defaultPool.getId() : null)
                            .slaFirstResponseHours(globalDefaults.getSlaFirstResponseHours())
                            .quotationValidityDays(globalDefaults.getQuotationValidityDays())
                            .leadQualificationScoreThreshold(globalDefaults.getLeadQualificationScoreThreshold())
                            .baseCurrency(globalDefaults.getBaseCurrency())
                            .autoAssignLeads(globalDefaults.getAutoAssignLeads())
                            .autoConvertOnApproval(globalDefaults.getAutoConvertOnApproval())
                            .enableDeduplication(globalDefaults.getEnableDeduplication())
                            .businessHoursStart(globalDefaults.getBusinessHoursStart())
                            .businessHoursEnd(globalDefaults.getBusinessHoursEnd())
                            .workingDays(globalDefaults.getWorkingDays())
                            .taxDisplayMode(globalDefaults.getTaxDisplayMode())
                            .maxSalesRepDiscountPct(globalDefaults.getMaxSalesRepDiscountPct())
                            .staleDealThresholdDays(globalDefaults.getStaleDealThresholdDays())
                            .requireClosedLostReason(globalDefaults.getRequireClosedLostReason())
                            .hotLeadScoreThreshold(globalDefaults.getHotLeadScoreThreshold())
                            .followUpCadenceDays(globalDefaults.getFollowUpCadenceDays())
                            .duplicateLeadHandling(globalDefaults.getDuplicateLeadHandling())
                            .defaultLeadAssignmentMode(globalDefaults.getDefaultLeadAssignmentMode())
                            .autoCreateOpportunityOnConversion(globalDefaults.getAutoCreateOpportunityOnConversion())
                            .autoScheduleStageFollowUpTasks(globalDefaults.getAutoScheduleStageFollowUpTasks())
                            .workingTimezone(globalDefaults.getWorkingTimezone())
                            .notifyAssigneeOnLeadOrTask(globalDefaults.getNotifyAssigneeOnLeadOrTask())
                            .activityReminderMinutesBefore(globalDefaults.getActivityReminderMinutesBefore())
                            .build();
                    setting.setCompanyId(companyId);
                    try {
                        companySettingRepository.save(setting);
                    } catch (Exception e) {
                        log.debug("Concurrent company setting initialization for [{}]: {}", companyId, e.getMessage());
                    }
                });

        if (seedRules) {
            return seedMissingStarterAutomationTemplates(companyId, globalDefaults, defaultPool);
        }
        return 0;
    }

    @Override
    @Transactional(readOnly = true)
    public SystemCrmDefaultConfigDto getSystemDefaults() {
        return toSystemDefaultDto(loadOrCreateGlobalConfig());
    }

    @Override
    public SystemCrmDefaultConfigDto updateSystemDefaults(SystemCrmDefaultConfigDto dto) {
        SystemCrmDefaultConfig config = loadOrCreateGlobalConfig();
        if (dto.getSlaFirstResponseHours() != null) config.setSlaFirstResponseHours(dto.getSlaFirstResponseHours());
        if (dto.getQuotationValidityDays() != null) config.setQuotationValidityDays(dto.getQuotationValidityDays());
        if (dto.getLeadQualificationScoreThreshold() != null) {
            config.setLeadQualificationScoreThreshold(dto.getLeadQualificationScoreThreshold());
        }
        if (dto.getBaseCurrency() != null && !dto.getBaseCurrency().isBlank()) {
            config.setBaseCurrency(dto.getBaseCurrency().trim().toUpperCase());
        }
        if (dto.getAutoAssignLeads() != null) config.setAutoAssignLeads(dto.getAutoAssignLeads());
        if (dto.getAutoConvertOnApproval() != null) config.setAutoConvertOnApproval(dto.getAutoConvertOnApproval());
        if (dto.getEnableDeduplication() != null) config.setEnableDeduplication(dto.getEnableDeduplication());
        if (dto.getBusinessHoursStart() != null) config.setBusinessHoursStart(dto.getBusinessHoursStart());
        if (dto.getBusinessHoursEnd() != null) config.setBusinessHoursEnd(dto.getBusinessHoursEnd());
        if (dto.getWorkingDays() != null) config.setWorkingDays(dto.getWorkingDays());
        if (dto.getTaxDisplayMode() != null && !dto.getTaxDisplayMode().isBlank()) {
            config.setTaxDisplayMode(dto.getTaxDisplayMode().trim().toUpperCase());
        }
        if (dto.getMaxSalesRepDiscountPct() != null) config.setMaxSalesRepDiscountPct(dto.getMaxSalesRepDiscountPct());
        if (dto.getStaleDealThresholdDays() != null) config.setStaleDealThresholdDays(dto.getStaleDealThresholdDays());
        if (dto.getRequireClosedLostReason() != null) config.setRequireClosedLostReason(dto.getRequireClosedLostReason());
        if (dto.getHotLeadScoreThreshold() != null) config.setHotLeadScoreThreshold(dto.getHotLeadScoreThreshold());
        if (dto.getFollowUpCadenceDays() != null) config.setFollowUpCadenceDays(dto.getFollowUpCadenceDays());
        if (dto.getDuplicateLeadHandling() != null && !dto.getDuplicateLeadHandling().isBlank()) {
            config.setDuplicateLeadHandling(dto.getDuplicateLeadHandling().trim().toUpperCase());
        }
        if (dto.getDefaultLeadAssignmentMode() != null && !dto.getDefaultLeadAssignmentMode().isBlank()) {
            config.setDefaultLeadAssignmentMode(dto.getDefaultLeadAssignmentMode().trim().toUpperCase());
        }
        if (dto.getAutoCreateOpportunityOnConversion() != null) {
            config.setAutoCreateOpportunityOnConversion(dto.getAutoCreateOpportunityOnConversion());
        }
        if (dto.getAutoScheduleStageFollowUpTasks() != null) {
            config.setAutoScheduleStageFollowUpTasks(dto.getAutoScheduleStageFollowUpTasks());
        }
        if (dto.getWorkingTimezone() != null && !dto.getWorkingTimezone().isBlank()) {
            config.setWorkingTimezone(dto.getWorkingTimezone().trim());
        }
        if (dto.getNotifyAssigneeOnLeadOrTask() != null) {
            config.setNotifyAssigneeOnLeadOrTask(dto.getNotifyAssigneeOnLeadOrTask());
        }
        if (dto.getActivityReminderMinutesBefore() != null) {
            config.setActivityReminderMinutesBefore(dto.getActivityReminderMinutesBefore());
        }
        if (dto.getStarterTemplates() != null && objectMapper != null) {
            try {
                config.setStarterTemplatesJson(objectMapper.writeValueAsString(dto.getStarterTemplates()));
            } catch (Exception e) {
                log.warn("Failed to serialize starter templates: {}", e.getMessage());
            }
        }
        config.setUpdatedBy(TenantUtils.getCurrentUserId());
        if (systemDefaultConfigRepository != null) {
            config = systemDefaultConfigRepository.save(config);
        }
        return toSystemDefaultDto(config);
    }

    @Override
    public SystemCrmSyncSummaryDto syncGlobalDefaultsToAllCompanies() {
        SystemCrmDefaultConfig globalDefaults = loadOrCreateGlobalConfig();

        Set<UUID> companyIds = new LinkedHashSet<>();
        List<UUID> settingCompanies = companySettingRepository.findDistinctActiveCompanyIds();
        if (settingCompanies != null) {
            companyIds.addAll(settingCompanies);
        }
        if (leadRepository != null) {
            List<UUID> leadCompanies = leadRepository.findDistinctActiveCompanyIds();
            if (leadCompanies != null) {
                companyIds.addAll(leadCompanies);
            }
        }
        if (tenantIntegrationRepository != null) {
            tenantIntegrationRepository.findAll().stream()
                    .filter(t -> !Boolean.TRUE.equals(t.getIsDeleted()) && t.getTenantId() != null)
                    .forEach(t -> companyIds.add(t.getTenantId()));
        }
        leadStatusRepository.findAll().stream()
                .filter(s -> !Boolean.TRUE.equals(s.getIsDeleted()) && s.getCompanyId() != null)
                .forEach(s -> companyIds.add(s.getCompanyId()));

        int syncedCompanies = 0;
        int rulesSeeded = 0;

        for (UUID companyId : companyIds) {
            ensureTenantDefaultsInitializedInternal(companyId, false);

            companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId).ifPresent(existing -> {
                boolean changed = false;
                if (existing.getSlaFirstResponseHours() == null) {
                    existing.setSlaFirstResponseHours(globalDefaults.getSlaFirstResponseHours());
                    changed = true;
                }
                if (existing.getQuotationValidityDays() == null) {
                    existing.setQuotationValidityDays(globalDefaults.getQuotationValidityDays());
                    changed = true;
                }
                if (existing.getLeadQualificationScoreThreshold() == null) {
                    existing.setLeadQualificationScoreThreshold(globalDefaults.getLeadQualificationScoreThreshold());
                    changed = true;
                }
                if (existing.getBaseCurrency() == null || existing.getBaseCurrency().isBlank()) {
                    existing.setBaseCurrency(globalDefaults.getBaseCurrency());
                    changed = true;
                }
                if (existing.getAutoAssignLeads() == null) {
                    existing.setAutoAssignLeads(globalDefaults.getAutoAssignLeads());
                    changed = true;
                }
                if (existing.getAutoConvertOnApproval() == null) {
                    existing.setAutoConvertOnApproval(globalDefaults.getAutoConvertOnApproval());
                    changed = true;
                }
                if (existing.getEnableDeduplication() == null) {
                    existing.setEnableDeduplication(globalDefaults.getEnableDeduplication());
                    changed = true;
                }
                if (existing.getBusinessHoursStart() == null) {
                    existing.setBusinessHoursStart(globalDefaults.getBusinessHoursStart());
                    changed = true;
                }
                if (existing.getBusinessHoursEnd() == null) {
                    existing.setBusinessHoursEnd(globalDefaults.getBusinessHoursEnd());
                    changed = true;
                }
                if (existing.getWorkingDays() == null || existing.getWorkingDays().isBlank()) {
                    existing.setWorkingDays(globalDefaults.getWorkingDays());
                    changed = true;
                }
                if (existing.getTaxDisplayMode() == null || existing.getTaxDisplayMode().isBlank()) {
                    existing.setTaxDisplayMode(globalDefaults.getTaxDisplayMode());
                    changed = true;
                }
                if (existing.getMaxSalesRepDiscountPct() == null) {
                    existing.setMaxSalesRepDiscountPct(globalDefaults.getMaxSalesRepDiscountPct());
                    changed = true;
                }
                if (existing.getStaleDealThresholdDays() == null) {
                    existing.setStaleDealThresholdDays(globalDefaults.getStaleDealThresholdDays());
                    changed = true;
                }
                if (existing.getRequireClosedLostReason() == null) {
                    existing.setRequireClosedLostReason(globalDefaults.getRequireClosedLostReason());
                    changed = true;
                }
                if (existing.getHotLeadScoreThreshold() == null) {
                    existing.setHotLeadScoreThreshold(globalDefaults.getHotLeadScoreThreshold());
                    changed = true;
                }
                if (existing.getFollowUpCadenceDays() == null) {
                    existing.setFollowUpCadenceDays(globalDefaults.getFollowUpCadenceDays());
                    changed = true;
                }
                if (existing.getDuplicateLeadHandling() == null || existing.getDuplicateLeadHandling().isBlank()) {
                    existing.setDuplicateLeadHandling(globalDefaults.getDuplicateLeadHandling());
                    changed = true;
                }
                if (existing.getDefaultLeadAssignmentMode() == null || existing.getDefaultLeadAssignmentMode().isBlank()) {
                    existing.setDefaultLeadAssignmentMode(globalDefaults.getDefaultLeadAssignmentMode());
                    changed = true;
                }
                if (existing.getAutoCreateOpportunityOnConversion() == null) {
                    existing.setAutoCreateOpportunityOnConversion(globalDefaults.getAutoCreateOpportunityOnConversion());
                    changed = true;
                }
                if (existing.getAutoScheduleStageFollowUpTasks() == null) {
                    existing.setAutoScheduleStageFollowUpTasks(globalDefaults.getAutoScheduleStageFollowUpTasks());
                    changed = true;
                }
                if (existing.getWorkingTimezone() == null || existing.getWorkingTimezone().isBlank()) {
                    existing.setWorkingTimezone(globalDefaults.getWorkingTimezone());
                    changed = true;
                }
                if (existing.getNotifyAssigneeOnLeadOrTask() == null) {
                    existing.setNotifyAssigneeOnLeadOrTask(globalDefaults.getNotifyAssigneeOnLeadOrTask());
                    changed = true;
                }
                if (existing.getActivityReminderMinutesBefore() == null) {
                    existing.setActivityReminderMinutesBefore(globalDefaults.getActivityReminderMinutesBefore());
                    changed = true;
                }
                if (changed) {
                    companySettingRepository.save(existing);
                }
            });

            if (pipelineService != null) {
                pipelineService.ensureDefaultPipelineInitialized(companyId);
            }

            CrmRoundRobinPool defaultPool = ensureDefaultRoundRobinPoolInitialized(companyId);
            rulesSeeded += seedMissingStarterAutomationTemplates(companyId, globalDefaults, defaultPool);
            syncedCompanies++;
        }

        log.info("Synced global CRM defaults to {} company/companies ({} starter rule(s) seeded)",
                syncedCompanies, rulesSeeded);

        return SystemCrmSyncSummaryDto.builder()
                .syncedCompaniesCount(syncedCompanies)
                .rulesSeededCount(rulesSeeded)
                .build();
    }

    private CrmRoundRobinPool ensureDefaultRoundRobinPoolInitialized(UUID companyId) {
        if (roundRobinPoolRepository == null || companyId == null) {
            return null;
        }
        try {
            CrmRoundRobinPool pool = roundRobinPoolRepository
                    .findByCompanyIdAndPoolCodeAndIsDeletedFalse(companyId, DEFAULT_POOL_CODE)
                    .orElseGet(() -> {
                        CrmRoundRobinPool created = CrmRoundRobinPool.builder()
                                .poolName(DEFAULT_POOL_NAME)
                                .poolCode(DEFAULT_POOL_CODE)
                                .routingStrategy(RoundRobinStrategy.ROUND_ROBIN)
                                .isActive(true)
                                .isDefault(true)
                                .isSystemDefault(true)
                                .build();
                        created.setCompanyId(companyId);
                        return roundRobinPoolRepository.save(created);
                    });

            if (roundRobinMemberRepository != null) {
                List<CrmRoundRobinMember> existingMembers = roundRobinMemberRepository
                        .findByCompanyIdAndPoolIdAndIsActiveTrueAndIsDeletedFalse(companyId, pool.getId());
                if (existingMembers.isEmpty()) {
                    Set<UUID> candidateUsers = new LinkedHashSet<>();
                    companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId)
                            .ifPresent(cs -> {
                                if (cs.getDefaultOwnerUserId() != null) {
                                    candidateUsers.add(cs.getDefaultOwnerUserId());
                                }
                                if (cs.getCreatedBy() != null) {
                                    candidateUsers.add(cs.getCreatedBy());
                                }
                            });
                    UUID currentUserId = TenantUtils.getCurrentUserId();
                    if (currentUserId != null) {
                        candidateUsers.add(currentUserId);
                    }
                    if (candidateUsers.isEmpty()) {
                        log.warn("Initialized default Round-Robin pool [{}] for company [{}] with 0 active members (no user context available). Add sales reps in CRM Automation -> Round-Robin Pools.",
                                pool.getId(), companyId);
                    }
                    for (UUID userId : candidateUsers) {
                        CrmRoundRobinMember member = CrmRoundRobinMember.builder()
                                .poolId(pool.getId())
                                .userId(userId)
                                .weight(1)
                                .maxDailyLeads(100)
                                .currentLeadsToday(0)
                                .isActive(true)
                                .build();
                        member.setCompanyId(companyId);
                        roundRobinMemberRepository.save(member);
                    }
                }
            }
            return pool;
        } catch (Exception e) {
            log.warn("Could not initialize default round-robin pool for company [{}]: {}", companyId, e.getMessage());
            return null;
        }
    }

    private int seedMissingStarterAutomationTemplates(UUID companyId, SystemCrmDefaultConfig globalDefaults, CrmRoundRobinPool defaultPool) {
        if (automationRuleRepository == null || automationActionRepository == null) {
            return 0;
        }
        int seeded = 0;
        try {
            List<CrmAutomationRule> existingRules = automationRuleRepository.findByCompanyIdAndIsDeletedFalse(companyId);
            Set<String> existingCodes = existingRules.stream()
                    .map(CrmAutomationRule::getRuleCode)
                    .filter(c -> c != null && !c.isBlank())
                    .map(String::toUpperCase)
                    .collect(Collectors.toSet());
            Set<String> existingTemplateKeys = existingRules.stream()
                    .map(CrmAutomationRule::getTemplateKey)
                    .filter(k -> k != null && !k.isBlank())
                    .map(String::toUpperCase)
                    .collect(Collectors.toSet());
            Set<String> existingNames = existingRules.stream()
                    .map(CrmAutomationRule::getRuleName)
                    .filter(n -> n != null && !n.isBlank())
                    .map(String::toLowerCase)
                    .collect(Collectors.toSet());

            List<SystemCrmDefaultConfigDto.StarterTemplateDto> templates = parseStarterTemplates(globalDefaults.getStarterTemplatesJson());
            int order = existingRules.size() + 1;
            for (SystemCrmDefaultConfigDto.StarterTemplateDto tpl : templates) {
                if (!Boolean.TRUE.equals(tpl.getEnabled())) {
                    continue;
                }
                String rawActionType = tpl.getActionType() != null ? tpl.getActionType().trim().toUpperCase() : "";
                // Avoid duplicating task/activity rules handled by workflow-service
                if ("CREATE_TASK".equals(rawActionType) || "LOG_ACTIVITY".equals(rawActionType)) {
                    continue;
                }

                String code = tpl.getTemplateCode() != null ? tpl.getTemplateCode().trim().toUpperCase() : "";
                String name = tpl.getName() != null ? tpl.getName().trim().toLowerCase() : "";
                if ((!code.isEmpty() && (existingCodes.contains(code) || existingTemplateKeys.contains(code)))
                        || (!name.isEmpty() && existingNames.contains(name))) {
                    continue;
                }

                AutomationTrigger trigger = AutomationTrigger.valueOf(tpl.getTriggerEvent());
                AutomationActionType actionType = resolveActionType(rawActionType);
                String payloadJson = enrichActionPayload(actionType, tpl.getActionPayloadJson(), defaultPool);

                CrmAutomationRule rule = CrmAutomationRule.builder()
                        .ruleCode(code)
                        .templateKey(code)
                        .ruleName(tpl.getName())
                        .description(tpl.getDescription())
                        .triggerEvent(trigger)
                        .entityType("LEAD")
                        .filterConditionsJson(tpl.getFilterConditionsJson())
                        .executionOrder(order * 10)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build();
                rule.setCompanyId(companyId);
                CrmAutomationRule savedRule = automationRuleRepository.save(rule);

                CrmAutomationAction action = CrmAutomationAction.builder()
                        .ruleId(savedRule.getId())
                        .actionOrder(1)
                        .actionType(actionType)
                        .actionPayloadJson(payloadJson)
                        .delayMinutes(0)
                        .build();
                action.setCompanyId(companyId);
                automationActionRepository.save(action);

                if (!code.isEmpty()) {
                    existingCodes.add(code);
                    existingTemplateKeys.add(code);
                }
                if (!name.isEmpty()) existingNames.add(name);
                order++;
                seeded++;
            }
        } catch (Exception e) {
            log.warn("Could not sync starter automation templates for company [{}]: {}", companyId, e.getMessage());
        }
        return seeded;
    }

    private AutomationActionType resolveActionType(String rawActionType) {
        if ("ASSIGN_ROUND_ROBIN".equals(rawActionType)) {
            return AutomationActionType.AUTO_ASSIGN_ROUND_ROBIN;
        }
        if ("UPDATE_STATUS".equals(rawActionType)) {
            return AutomationActionType.UPDATE_FIELD;
        }
        return AutomationActionType.valueOf(rawActionType);
    }

    private String enrichActionPayload(AutomationActionType actionType, String rawPayload, CrmRoundRobinPool defaultPool) {
        String payload = (rawPayload != null && !rawPayload.isBlank()) ? rawPayload : "{}";
        if (actionType == AutomationActionType.AUTO_ASSIGN_ROUND_ROBIN && defaultPool != null && !payload.contains("poolId")) {
            return "{\"poolId\":\"" + defaultPool.getId() + "\",\"poolCode\":\"" + DEFAULT_POOL_CODE + "\",\"poolName\":\"" + DEFAULT_POOL_NAME + "\"}";
        }
        return payload;
    }

    private SystemCrmDefaultConfig loadOrCreateGlobalConfig() {
        if (systemDefaultConfigRepository == null) {
            return buildFallbackGlobalConfig();
        }
        return systemDefaultConfigRepository.findByConfigKey(SystemCrmDefaultConfig.GLOBAL_KEY)
                .orElseGet(() -> {
                    SystemCrmDefaultConfig created = buildFallbackGlobalConfig();
                    try {
                        return systemDefaultConfigRepository.save(created);
                    } catch (Exception e) {
                        return created;
                    }
                });
    }

    private SystemCrmDefaultConfig buildFallbackGlobalConfig() {
        return SystemCrmDefaultConfig.builder()
                .configKey(SystemCrmDefaultConfig.GLOBAL_KEY)
                .slaFirstResponseHours(4)
                .quotationValidityDays(30)
                .leadQualificationScoreThreshold(50)
                .baseCurrency("INR")
                .autoAssignLeads(true)
                .autoConvertOnApproval(true)
                .enableDeduplication(true)
                .businessHoursStart(LocalTime.of(9, 30))
                .businessHoursEnd(LocalTime.of(18, 30))
                .workingDays("MON,TUE,WED,THU,FRI,SAT")
                .starterTemplatesJson(defaultStarterTemplatesJson())
                .build();
    }

    private String defaultStarterTemplatesJson() {
        return "[{\"templateCode\":\"DEFAULT_INBOUND_LEAD_ROUND_ROBIN\",\"name\":\"Inbound Website & Social Lead Round-Robin\",\"triggerEvent\":\"LEAD_CREATED\",\"actionType\":\"AUTO_ASSIGN_ROUND_ROBIN\",\"filterConditionsJson\":\"source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null\",\"actionPayloadJson\":\"{\\\"poolCode\\\":\\\"DEFAULT_INBOUND_SALES_POOL\\\",\\\"poolName\\\":\\\"Default Inbound Sales Pool\\\"}\",\"description\":\"Distributes inbound website, Meta/Facebook, Instagram, and direct leads via Default Inbound Sales Pool.\",\"enabled\":true},{\"templateCode\":\"DEFAULT_MARKETPLACE_LEAD_ROUND_ROBIN\",\"name\":\"Marketplace Lead Round-Robin (IndiaMART / TradeIndia)\",\"triggerEvent\":\"LEAD_CREATED\",\"actionType\":\"AUTO_ASSIGN_ROUND_ROBIN\",\"filterConditionsJson\":\"source == 'INDIAMART' || source == 'TRADEINDIA'\",\"actionPayloadJson\":\"{\\\"poolCode\\\":\\\"DEFAULT_INBOUND_SALES_POOL\\\",\\\"poolName\\\":\\\"Default Inbound Sales Pool\\\"}\",\"description\":\"Routes IndiaMART and TradeIndia marketplace inquiries to the Default Inbound Sales Pool.\",\"enabled\":true},{\"templateCode\":\"DEFAULT_HOT_LEAD_AUTO_QUALIFY\",\"name\":\"Hot Lead Auto-Qualify (Score >= 70)\",\"triggerEvent\":\"LEAD_CREATED\",\"actionType\":\"UPDATE_FIELD\",\"filterConditionsJson\":\"score >= 70 && status == 'NEW'\",\"actionPayloadJson\":\"{\\\"status\\\":\\\"QUALIFIED\\\"}\",\"description\":\"Automatically moves high-scoring new leads (score >= 70) to QUALIFIED status.\",\"enabled\":true}]";
    }

    private List<SystemCrmDefaultConfigDto.StarterTemplateDto> parseStarterTemplates(String json) {
        if (json == null || json.isBlank() || objectMapper == null) {
            return defaultStarterTemplatesList();
        }
        try {
            List<SystemCrmDefaultConfigDto.StarterTemplateDto> parsed = objectMapper.readValue(
                    json, new TypeReference<List<SystemCrmDefaultConfigDto.StarterTemplateDto>>() {});
            List<SystemCrmDefaultConfigDto.StarterTemplateDto> filtered = parsed.stream()
                    .filter(t -> t.getActionType() == null
                            || (!"CREATE_TASK".equalsIgnoreCase(t.getActionType())
                                && !"LOG_ACTIVITY".equalsIgnoreCase(t.getActionType())))
                    .collect(Collectors.toList());
            boolean hasLeadRoutingDefaults = filtered.stream()
                    .anyMatch(t -> t.getTemplateCode() != null && t.getTemplateCode().startsWith("DEFAULT_"));
            return hasLeadRoutingDefaults ? filtered : defaultStarterTemplatesList();
        } catch (Exception e) {
            log.warn("Failed to parse starter templates JSON: {}", e.getMessage());
            return defaultStarterTemplatesList();
        }
    }

    private List<SystemCrmDefaultConfigDto.StarterTemplateDto> defaultStarterTemplatesList() {
        return List.of(
                SystemCrmDefaultConfigDto.StarterTemplateDto.builder()
                        .templateCode("DEFAULT_INBOUND_LEAD_ROUND_ROBIN")
                        .name("Inbound Website & Social Lead Round-Robin")
                        .triggerEvent("LEAD_CREATED")
                        .actionType("AUTO_ASSIGN_ROUND_ROBIN")
                        .filterConditionsJson("source == 'WEBSITE_FORM' || source == 'FACEBOOK_LEAD_ADS' || source == 'INSTAGRAM' || source == null")
                        .actionPayloadJson("{\"poolCode\":\"DEFAULT_INBOUND_SALES_POOL\",\"poolName\":\"Default Inbound Sales Pool\"}")
                        .description("Distributes inbound website, Meta/Facebook, Instagram, and direct leads via Default Inbound Sales Pool.")
                        .enabled(true)
                        .build(),
                SystemCrmDefaultConfigDto.StarterTemplateDto.builder()
                        .templateCode("DEFAULT_MARKETPLACE_LEAD_ROUND_ROBIN")
                        .name("Marketplace Lead Round-Robin (IndiaMART / TradeIndia)")
                        .triggerEvent("LEAD_CREATED")
                        .actionType("AUTO_ASSIGN_ROUND_ROBIN")
                        .filterConditionsJson("source == 'INDIAMART' || source == 'TRADEINDIA'")
                        .actionPayloadJson("{\"poolCode\":\"DEFAULT_INBOUND_SALES_POOL\",\"poolName\":\"Default Inbound Sales Pool\"}")
                        .description("Routes IndiaMART and TradeIndia marketplace inquiries to the Default Inbound Sales Pool.")
                        .enabled(true)
                        .build(),
                SystemCrmDefaultConfigDto.StarterTemplateDto.builder()
                        .templateCode("DEFAULT_HOT_LEAD_AUTO_QUALIFY")
                        .name("Hot Lead Auto-Qualify (Score >= 70)")
                        .triggerEvent("LEAD_CREATED")
                        .actionType("UPDATE_FIELD")
                        .filterConditionsJson("score >= 70 && status == 'NEW'")
                        .actionPayloadJson("{\"status\":\"QUALIFIED\"}")
                        .description("Automatically moves high-scoring new leads (score >= 70) to QUALIFIED status.")
                        .enabled(true)
                        .build()
        );
    }

    private SystemCrmDefaultConfigDto toSystemDefaultDto(SystemCrmDefaultConfig config) {
        return SystemCrmDefaultConfigDto.builder()
                .slaFirstResponseHours(config.getSlaFirstResponseHours())
                .quotationValidityDays(config.getQuotationValidityDays())
                .leadQualificationScoreThreshold(config.getLeadQualificationScoreThreshold())
                .baseCurrency(config.getBaseCurrency())
                .autoAssignLeads(config.getAutoAssignLeads())
                .autoConvertOnApproval(config.getAutoConvertOnApproval())
                .enableDeduplication(config.getEnableDeduplication())
                .businessHoursStart(config.getBusinessHoursStart())
                .businessHoursEnd(config.getBusinessHoursEnd())
                .workingDays(config.getWorkingDays())
                .taxDisplayMode(config.getTaxDisplayMode())
                .maxSalesRepDiscountPct(config.getMaxSalesRepDiscountPct())
                .staleDealThresholdDays(config.getStaleDealThresholdDays())
                .requireClosedLostReason(config.getRequireClosedLostReason())
                .hotLeadScoreThreshold(config.getHotLeadScoreThreshold())
                .followUpCadenceDays(config.getFollowUpCadenceDays())
                .duplicateLeadHandling(config.getDuplicateLeadHandling())
                .defaultLeadAssignmentMode(config.getDefaultLeadAssignmentMode())
                .autoCreateOpportunityOnConversion(config.getAutoCreateOpportunityOnConversion())
                .autoScheduleStageFollowUpTasks(config.getAutoScheduleStageFollowUpTasks())
                .workingTimezone(config.getWorkingTimezone())
                .notifyAssigneeOnLeadOrTask(config.getNotifyAssigneeOnLeadOrTask())
                .activityReminderMinutesBefore(config.getActivityReminderMinutesBefore())
                .defaultRoundRobinPool(SystemCrmDefaultConfigDto.DefaultRoundRobinPoolDto.builder()
                        .poolCode(DEFAULT_POOL_CODE)
                        .poolName(DEFAULT_POOL_NAME)
                        .routingStrategy(RoundRobinStrategy.ROUND_ROBIN.name())
                        .isActive(true)
                        .isDefault(true)
                        .isSystemDefault(true)
                        .build())
                .starterTemplates(parseStarterTemplates(config.getStarterTemplatesJson()))
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    // Legacy method removed: seedMissingStarterAutomationTemplates handles idempotent seeding.

    @Override
    @Transactional(readOnly = true)
    public CrmCompanySetting getCompanySetting(UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        return companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId)
                .orElseGet(() -> {
                    CrmCompanySetting defaultSetting = CrmCompanySetting.builder().build();
                    defaultSetting.setCompanyId(companyId);
                    return defaultSetting;
                });
    }

    @Override
    public CrmCompanySetting updateCompanySetting(CrmCompanySetting setting, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        ensureTenantDefaultsInitialized(companyId);
        CrmCompanySetting existing = companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId)
                .orElseGet(() -> {
                    CrmCompanySetting s = CrmCompanySetting.builder().build();
                    s.setCompanyId(companyId);
                    return s;
                });

        validateCompanySettingInputs(setting);
        if (setting.getDefaultPipelineId() != null) existing.setDefaultPipelineId(setting.getDefaultPipelineId());
        if (setting.getDefaultLeadSourceId() != null) existing.setDefaultLeadSourceId(setting.getDefaultLeadSourceId());
        if (setting.getAutoAssignLeads() != null) existing.setAutoAssignLeads(setting.getAutoAssignLeads());
        if (setting.getRoundRobinStrategy() != null) existing.setRoundRobinStrategy(setting.getRoundRobinStrategy());
        if (setting.getQuotationValidityDays() != null) existing.setQuotationValidityDays(setting.getQuotationValidityDays());
        if (setting.getRequireDiscountApproval() != null) existing.setRequireDiscountApproval(setting.getRequireDiscountApproval());
        if (setting.getDiscountApprovalThreshold() != null) existing.setDiscountApprovalThreshold(setting.getDiscountApprovalThreshold());
        if (setting.getEnableDeduplication() != null) existing.setEnableDeduplication(setting.getEnableDeduplication());
        if (setting.getDedupMatchFields() != null) existing.setDedupMatchFields(setting.getDedupMatchFields());
        if (setting.getBaseCurrency() != null && !setting.getBaseCurrency().isBlank()) {
            existing.setBaseCurrency(setting.getBaseCurrency().trim().toUpperCase());
        }
        if (setting.getBusinessHoursStart() != null) existing.setBusinessHoursStart(setting.getBusinessHoursStart());
        if (setting.getBusinessHoursEnd() != null) existing.setBusinessHoursEnd(setting.getBusinessHoursEnd());
        if (setting.getWorkingDays() != null) existing.setWorkingDays(setting.getWorkingDays());
        if (setting.getSlaFirstResponseHours() != null) existing.setSlaFirstResponseHours(setting.getSlaFirstResponseHours());
        if (setting.getEnableAiScoring() != null) existing.setEnableAiScoring(setting.getEnableAiScoring());
        if (setting.getDefaultOwnerUserId() != null) existing.setDefaultOwnerUserId(setting.getDefaultOwnerUserId());
        if (setting.getDefaultRoundRobinPoolId() != null) existing.setDefaultRoundRobinPoolId(setting.getDefaultRoundRobinPoolId());
        if (setting.getLeadQualificationScoreThreshold() != null) existing.setLeadQualificationScoreThreshold(setting.getLeadQualificationScoreThreshold());
        if (setting.getAutoConvertOnApproval() != null) existing.setAutoConvertOnApproval(setting.getAutoConvertOnApproval());
        if (setting.getTaxDisplayMode() != null && !setting.getTaxDisplayMode().isBlank()) {
            existing.setTaxDisplayMode(setting.getTaxDisplayMode().trim().toUpperCase());
        }
        if (setting.getMaxSalesRepDiscountPct() != null) existing.setMaxSalesRepDiscountPct(setting.getMaxSalesRepDiscountPct());
        if (setting.getStaleDealThresholdDays() != null) existing.setStaleDealThresholdDays(setting.getStaleDealThresholdDays());
        if (setting.getRequireClosedLostReason() != null) existing.setRequireClosedLostReason(setting.getRequireClosedLostReason());
        if (setting.getHotLeadScoreThreshold() != null) existing.setHotLeadScoreThreshold(setting.getHotLeadScoreThreshold());
        if (setting.getFollowUpCadenceDays() != null) existing.setFollowUpCadenceDays(setting.getFollowUpCadenceDays());
        if (setting.getDuplicateLeadHandling() != null && !setting.getDuplicateLeadHandling().isBlank()) {
            existing.setDuplicateLeadHandling(setting.getDuplicateLeadHandling().trim().toUpperCase());
        }
        if (setting.getDefaultLeadAssignmentMode() != null && !setting.getDefaultLeadAssignmentMode().isBlank()) {
            existing.setDefaultLeadAssignmentMode(setting.getDefaultLeadAssignmentMode().trim().toUpperCase());
        }
        if (setting.getAutoCreateOpportunityOnConversion() != null) {
            existing.setAutoCreateOpportunityOnConversion(setting.getAutoCreateOpportunityOnConversion());
        }
        if (setting.getAutoScheduleStageFollowUpTasks() != null) {
            existing.setAutoScheduleStageFollowUpTasks(setting.getAutoScheduleStageFollowUpTasks());
        }
        if (setting.getWorkingTimezone() != null && !setting.getWorkingTimezone().isBlank()) {
            existing.setWorkingTimezone(setting.getWorkingTimezone().trim());
        }
        if (setting.getNotifyAssigneeOnLeadOrTask() != null) {
            existing.setNotifyAssigneeOnLeadOrTask(setting.getNotifyAssigneeOnLeadOrTask());
        }
        if (setting.getActivityReminderMinutesBefore() != null) {
            existing.setActivityReminderMinutesBefore(setting.getActivityReminderMinutesBefore());
        }

        return companySettingRepository.save(existing);
    }

    private void validateCompanySettingInputs(CrmCompanySetting setting) {
        if (setting == null) {
            return;
        }
        if (setting.getQuotationValidityDays() != null && setting.getQuotationValidityDays() <= 0) {
            throw new IllegalArgumentException("Default quotation validity days must be greater than 0");
        }
        if (setting.getStaleDealThresholdDays() != null && setting.getStaleDealThresholdDays() <= 0) {
            throw new IllegalArgumentException("Stale deal threshold days must be greater than 0");
        }
        if (setting.getSlaFirstResponseHours() != null && setting.getSlaFirstResponseHours() <= 0) {
            throw new IllegalArgumentException("First touch SLA hours must be greater than 0");
        }
        if (setting.getFollowUpCadenceDays() != null && setting.getFollowUpCadenceDays() <= 0) {
            throw new IllegalArgumentException("Follow-up cadence days must be greater than 0");
        }
        if (setting.getLeadQualificationScoreThreshold() != null
                && (setting.getLeadQualificationScoreThreshold() < 0 || setting.getLeadQualificationScoreThreshold() > 100)) {
            throw new IllegalArgumentException("Lead qualification score threshold must be between 0 and 100");
        }
        if (setting.getHotLeadScoreThreshold() != null
                && (setting.getHotLeadScoreThreshold() < 0 || setting.getHotLeadScoreThreshold() > 100)) {
            throw new IllegalArgumentException("Hot lead score threshold must be between 0 and 100");
        }
        if (setting.getMaxSalesRepDiscountPct() != null
                && (setting.getMaxSalesRepDiscountPct().doubleValue() < 0 || setting.getMaxSalesRepDiscountPct().doubleValue() > 100)) {
            throw new IllegalArgumentException("Max sales rep discount percentage must be between 0 and 100");
        }
        if (setting.getActivityReminderMinutesBefore() != null && setting.getActivityReminderMinutesBefore() < 0) {
            throw new IllegalArgumentException("Activity reminder minutes before cannot be negative");
        }
    }

    @Override
    public List<CrmLeadStatus> getLeadStatuses(UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        List<CrmLeadStatus> list = leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        if (list.isEmpty()) {
            list = seedDefaultLeadStatuses(companyId);
        }
        return list;
    }

    @Override
    public CrmLeadStatus createLeadStatus(CrmLeadStatus status, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        if (status == null || status.getStatusName() == null || status.getStatusName().isBlank()) {
            throw new IllegalArgumentException("Status name is required");
        }
        String name = status.getStatusName().trim();
        String code = (status.getStatusCode() != null && !status.getStatusCode().isBlank())
                ? status.getStatusCode().trim().toUpperCase().replaceAll("[^A-Z0-9]+", "_")
                : name.toUpperCase().replaceAll("[^A-Z0-9]+", "_");
        leadStatusRepository.findByCompanyIdAndStatusCodeAndIsDeletedFalse(companyId, code)
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Lead status code already exists: " + code);
                });
        List<CrmLeadStatus> existingAll = leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        int nextOrder = existingAll.stream().mapToInt(s -> s.getDisplayOrder() != null ? s.getDisplayOrder() : 0).max().orElse(0) + 1;

        CrmLeadStatus entity = CrmLeadStatus.builder()
                .statusCode(code)
                .statusName(name)
                .statusCategory(status.getStatusCategory() != null ? status.getStatusCategory() : LeadStatusCategory.OPEN)
                .displayOrder(status.getDisplayOrder() != null ? status.getDisplayOrder() : nextOrder)
                .colorCode(status.getColorCode() != null && !status.getColorCode().isBlank() ? status.getColorCode() : "#3B82F6")
                .isDefault(Boolean.TRUE.equals(status.getIsDefault()))
                .isActive(status.getIsActive() != null ? status.getIsActive() : true)
                .build();
        entity.setCompanyId(companyId);
        return leadStatusRepository.save(entity);
    }

    @Override
    public CrmLeadStatus updateLeadStatus(UUID id, CrmLeadStatus status, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLeadStatus existing = leadStatusRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new IllegalArgumentException("Lead status not found: " + id));
        if (status.getStatusName() != null && !status.getStatusName().isBlank()) {
            existing.setStatusName(status.getStatusName().trim());
        }
        if (status.getStatusCategory() != null) {
            existing.setStatusCategory(status.getStatusCategory());
        }
        if (status.getDisplayOrder() != null) {
            existing.setDisplayOrder(status.getDisplayOrder());
        }
        if (status.getColorCode() != null && !status.getColorCode().isBlank()) {
            existing.setColorCode(status.getColorCode());
        }
        if (status.getIsActive() != null) {
            existing.setIsActive(status.getIsActive());
        }
        return leadStatusRepository.save(existing);
    }

    @Override
    public void deleteLeadStatus(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLeadStatus existing = leadStatusRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new IllegalArgumentException("Lead status not found: " + id));
        existing.setIsDeleted(true);
        leadStatusRepository.save(existing);
    }

    private List<CrmLeadStatus> seedDefaultLeadStatuses(UUID companyId) {
        log.info("Auto-seeding standard CRM lead statuses for company [{}]", companyId);
        List<CrmLeadStatus> defaults = List.of(
            CrmLeadStatus.builder().statusCode("NEW").statusName("New / Open").statusCategory(LeadStatusCategory.OPEN).displayOrder(1).colorCode("#3B82F6").isDefault(true).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("CONTACTED").statusName("Contacted").statusCategory(LeadStatusCategory.OPEN).displayOrder(2).colorCode("#F59E0B").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("QUALIFIED").statusName("Qualified").statusCategory(LeadStatusCategory.QUALIFIED).displayOrder(3).colorCode("#10B981").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("PROPOSAL").statusName("Proposal Sent").statusCategory(LeadStatusCategory.OPEN).displayOrder(4).colorCode("#6366F1").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("NEGOTIATION").statusName("In Negotiation").statusCategory(LeadStatusCategory.OPEN).displayOrder(5).colorCode("#8B5CF6").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("UNQUALIFIED").statusName("Unqualified").statusCategory(LeadStatusCategory.UNQUALIFIED).displayOrder(6).colorCode("#6B7280").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("CONVERTED").statusName("Converted to Deal").statusCategory(LeadStatusCategory.CONVERTED).displayOrder(7).colorCode("#059669").isDefault(false).isActive(true).build(),
            CrmLeadStatus.builder().statusCode("LOST").statusName("Lost Lead").statusCategory(LeadStatusCategory.RECYCLED).displayOrder(8).colorCode("#EF4444").isDefault(false).isActive(true).build()
        );
        for (CrmLeadStatus s : defaults) {
            s.setCompanyId(companyId);
        }
        try {
            return leadStatusRepository.saveAll(defaults);
        } catch (Exception e) {
            log.warn("Could not save auto-seeded lead statuses: {}", e.getMessage());
            return leadStatusRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        }
    }

    @Override
    public List<CrmLeadSource> getLeadSources(UUID requestCompanyId) {
        return getLeadSources(requestCompanyId, false);
    }

    @Override
    public List<CrmLeadSource> getLeadSources(UUID requestCompanyId, boolean includeInactive) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        List<CrmLeadSource> list = includeInactive
                ? leadSourceRepository.findByCompanyIdAndIsDeletedFalseOrderBySourceNameAsc(companyId)
                : leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        if (list.isEmpty() && leadSourceRepository.findByCompanyIdAndIsDeletedFalseOrderBySourceNameAsc(companyId).isEmpty()) {
            list = seedDefaultLeadSources(companyId);
        }
        return list;
    }

    @Override
    public CrmLeadSource createLeadSource(CrmLeadSource source, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        if (source == null || source.getSourceName() == null || source.getSourceName().isBlank()) {
            throw new IllegalArgumentException("Source name is required");
        }
        String name = source.getSourceName().trim();
        String code = (source.getSourceCode() != null && !source.getSourceCode().isBlank())
                ? source.getSourceCode().trim().toUpperCase().replaceAll("[^A-Z0-9]+", "_")
                : name.toUpperCase().replaceAll("[^A-Z0-9]+", "_");
        leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(companyId, code)
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Lead source code already exists: " + code);
                });
        CrmLeadSource entity = CrmLeadSource.builder()
                .sourceCode(code)
                .sourceName(name)
                .sourceCategory(source.getSourceCategory() != null && !source.getSourceCategory().isBlank()
                        ? source.getSourceCategory().trim().toUpperCase()
                        : "DIGITAL")
                .isActive(source.getIsActive() != null ? source.getIsActive() : true)
                .isSystem(false)
                .build();
        entity.setCompanyId(companyId);
        return leadSourceRepository.save(entity);
    }

    @Override
    public CrmLeadSource updateLeadSource(UUID id, CrmLeadSource source, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLeadSource existing = leadSourceRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new IllegalArgumentException("Lead source not found: " + id));
        if (source.getSourceName() != null && !source.getSourceName().isBlank()) {
            existing.setSourceName(source.getSourceName().trim());
        }
        if (source.getSourceCategory() != null && !source.getSourceCategory().isBlank()) {
            existing.setSourceCategory(source.getSourceCategory().trim().toUpperCase());
        }
        if (source.getIsActive() != null) {
            existing.setIsActive(source.getIsActive());
        }
        return leadSourceRepository.save(existing);
    }

    @Override
    public void deleteLeadSource(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLeadSource existing = leadSourceRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new IllegalArgumentException("Lead source not found: " + id));
        existing.setIsDeleted(true);
        leadSourceRepository.save(existing);
    }

    private List<CrmLeadSource> seedDefaultLeadSources(UUID companyId) {
        log.info("Auto-seeding standard CRM lead sources for company [{}]", companyId);
        List<CrmLeadSource> defaults = List.of(
            CrmLeadSource.builder().sourceCode("DIRECT").sourceName("Direct / Inbound").sourceCategory("INBOUND").isActive(true).isSystem(true).build(),
            CrmLeadSource.builder().sourceCode("WEBSITE").sourceName("Company Website").sourceCategory("DIGITAL").isActive(true).isSystem(true).build(),
            CrmLeadSource.builder().sourceCode("INDIAMART").sourceName("IndiaMART Marketplace").sourceCategory("MARKETPLACE").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("TRADEINDIA").sourceName("TradeIndia Marketplace").sourceCategory("MARKETPLACE").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("JUSTDIAL").sourceName("JustDial Portal").sourceCategory("MARKETPLACE").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("META_ADS").sourceName("Facebook / Instagram Ads").sourceCategory("DIGITAL").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("GOOGLE_ADS").sourceName("Google Ads").sourceCategory("DIGITAL").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("COLD_CALL").sourceName("Cold Outreach").sourceCategory("SALES").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("REFERRAL").sourceName("Customer Referral").sourceCategory("REFERRAL").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("EXHIBITION").sourceName("Trade Show / Exhibition").sourceCategory("OFFLINE").isActive(true).isSystem(false).build(),
            CrmLeadSource.builder().sourceCode("OTHER").sourceName("Other / General").sourceCategory("OTHER").isActive(true).isSystem(false).build()
        );
        for (CrmLeadSource s : defaults) {
            s.setCompanyId(companyId);
        }
        try {
            return leadSourceRepository.saveAll(defaults);
        } catch (Exception e) {
            log.warn("Could not save auto-seeded lead sources: {}", e.getMessage());
            return leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        }
    }

    @Override
    public List<CrmLostReason> getLostReasons(UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        List<CrmLostReason> list = lostReasonRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        if (list.isEmpty()) {
            list = seedDefaultLostReasons(companyId);
        }
        return list;
    }

    private List<CrmLostReason> seedDefaultLostReasons(UUID companyId) {
        log.info("Auto-seeding standard CRM lost reasons for company [{}]", companyId);
        List<CrmLostReason> defaults = List.of(
            CrmLostReason.builder().reasonCode("PRICE_HIGH").reasonLabel("Price Too High").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("COMPETITOR").reasonLabel("Chose Competitor").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("NO_BUDGET").reasonLabel("No Budget / Project Cancelled").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("NOT_RESPONSIVE").reasonLabel("Unresponsive / Ghosted").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("SPEC_MISMATCH").reasonLabel("Specification / Product Mismatch").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("TIMELINE_DELAY").reasonLabel("Timeline / Delivery Delay").applicableTo("BOTH").isActive(true).build(),
            CrmLostReason.builder().reasonCode("OTHER").reasonLabel("Other Reason").applicableTo("BOTH").isActive(true).build()
        );
        for (CrmLostReason r : defaults) {
            r.setCompanyId(companyId);
        }
        try {
            return lostReasonRepository.saveAll(defaults);
        } catch (Exception e) {
            log.warn("Could not save auto-seeded lost reasons: {}", e.getMessage());
            return lostReasonRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CrmTag> getTags(UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        return tagRepository.findByCompanyIdAndIsDeletedFalse(companyId);
    }

    @Override
    public CrmTag createTag(String tagName, String colorCode, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmTag tag = CrmTag.builder()
                .tagName(tagName)
                .colorCode(colorCode != null ? colorCode : "#10B981")
                .entityScope("GLOBAL")
                .build();
        tag.setCompanyId(companyId);
        return tagRepository.save(tag);
    }

    @Override
    public void deleteTag(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmTag existing = tagRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new IllegalArgumentException("Tag not found: " + id));
        existing.setIsDeleted(true);
        tagRepository.save(existing);
    }
}

