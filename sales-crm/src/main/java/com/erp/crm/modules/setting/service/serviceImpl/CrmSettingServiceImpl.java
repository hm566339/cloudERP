package com.erp.crm.modules.setting.service.serviceImpl;

import com.erp.crm.common.util.TenantUtils;
import com.erp.crm.modules.automation.entity.CrmAutomationAction;
import com.erp.crm.modules.automation.entity.CrmAutomationRule;
import com.erp.crm.modules.automation.enums.AutomationActionType;
import com.erp.crm.modules.automation.enums.AutomationTrigger;
import com.erp.crm.modules.automation.repository.CrmAutomationActionRepository;
import com.erp.crm.modules.automation.repository.CrmAutomationRuleRepository;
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
    private ObjectMapper objectMapper;

    @Autowired(required = false)
    private CrmLeadRepository leadRepository;

    @Autowired(required = false)
    private TenantIntegrationEntityRepository tenantIntegrationRepository;

    @Autowired(required = false)
    private CrmPipelineService pipelineService;

    @Override
    public void ensureTenantDefaultsInitialized(UUID companyId) {
        if (companyId == null) {
            return;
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

        companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId)
                .ifPresentOrElse(existing -> {
                    if (existing.getDefaultLeadSourceId() == null && directSourceId != null) {
                        existing.setDefaultLeadSourceId(directSourceId);
                        companySettingRepository.save(existing);
                    }
                }, () -> {
                    CrmCompanySetting setting = CrmCompanySetting.builder()
                            .defaultLeadSourceId(directSourceId)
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
                            .build();
                    setting.setCompanyId(companyId);
                    try {
                        companySettingRepository.save(setting);
                    } catch (Exception e) {
                        log.debug("Concurrent company setting initialization for [{}]: {}", companyId, e.getMessage());
                    }
                });

        seedStarterAutomationTemplatesIfEmpty(companyId, globalDefaults);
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
            ensureTenantDefaultsInitialized(companyId);

            companySettingRepository.findByCompanyIdAndIsDeletedFalse(companyId).ifPresent(existing -> {
                existing.setSlaFirstResponseHours(globalDefaults.getSlaFirstResponseHours());
                existing.setQuotationValidityDays(globalDefaults.getQuotationValidityDays());
                existing.setLeadQualificationScoreThreshold(globalDefaults.getLeadQualificationScoreThreshold());
                existing.setBaseCurrency(globalDefaults.getBaseCurrency());
                existing.setAutoAssignLeads(globalDefaults.getAutoAssignLeads());
                existing.setAutoConvertOnApproval(globalDefaults.getAutoConvertOnApproval());
                existing.setEnableDeduplication(globalDefaults.getEnableDeduplication());
                existing.setBusinessHoursStart(globalDefaults.getBusinessHoursStart());
                existing.setBusinessHoursEnd(globalDefaults.getBusinessHoursEnd());
                existing.setWorkingDays(globalDefaults.getWorkingDays());
                companySettingRepository.save(existing);
            });

            if (pipelineService != null) {
                pipelineService.ensureDefaultPipelineInitialized(companyId);
            }

            rulesSeeded += seedMissingStarterAutomationTemplates(companyId, globalDefaults);
            syncedCompanies++;
        }

        log.info("Synced global CRM defaults to {} company/companies ({} starter rule(s) seeded)",
                syncedCompanies, rulesSeeded);

        return SystemCrmSyncSummaryDto.builder()
                .syncedCompaniesCount(syncedCompanies)
                .rulesSeededCount(rulesSeeded)
                .build();
    }

    private int seedMissingStarterAutomationTemplates(UUID companyId, SystemCrmDefaultConfig globalDefaults) {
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
                String code = tpl.getTemplateCode() != null ? tpl.getTemplateCode().trim().toUpperCase() : "";
                String name = tpl.getName() != null ? tpl.getName().trim().toLowerCase() : "";
                if ((!code.isEmpty() && existingCodes.contains(code))
                        || (!name.isEmpty() && existingNames.contains(name))) {
                    continue;
                }

                AutomationTrigger trigger = AutomationTrigger.valueOf(tpl.getTriggerEvent());
                AutomationActionType actionType = AutomationActionType.valueOf(tpl.getActionType());

                CrmAutomationRule rule = CrmAutomationRule.builder()
                        .ruleCode(code)
                        .ruleName(tpl.getName())
                        .description(tpl.getDescription())
                        .triggerEvent(trigger)
                        .entityType("LEAD")
                        .filterConditionsJson(tpl.getFilterConditionsJson())
                        .executionOrder(order * 10)
                        .isActive(true)
                        .build();
                rule.setCompanyId(companyId);
                CrmAutomationRule savedRule = automationRuleRepository.save(rule);

                CrmAutomationAction action = CrmAutomationAction.builder()
                        .ruleId(savedRule.getId())
                        .actionOrder(1)
                        .actionType(actionType)
                        .actionPayloadJson(tpl.getActionPayloadJson())
                        .delayMinutes(0)
                        .build();
                action.setCompanyId(companyId);
                automationActionRepository.save(action);

                if (!code.isEmpty()) existingCodes.add(code);
                if (!name.isEmpty()) existingNames.add(name);
                order++;
                seeded++;
            }
        } catch (Exception e) {
            log.warn("Could not sync starter automation templates for company [{}]: {}", companyId, e.getMessage());
        }
        return seeded;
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
        return "[{\"templateCode\":\"LEAD_CREATED_FOLLOWUP_TASK\",\"name\":\"First-Touch Follow-Up Task on Lead Created\",\"triggerEvent\":\"LEAD_CREATED\",\"actionType\":\"CREATE_TASK\",\"filterConditionsJson\":\"{}\",\"actionPayloadJson\":\"{\\\"taskTitle\\\":\\\"First-Touch Follow-Up Call\\\",\\\"taskType\\\":\\\"CALL\\\",\\\"priority\\\":\\\"HIGH\\\",\\\"dueOffsetHours\\\":4}\",\"description\":\"Automatically creates a first-touch follow-up call task when a new lead is created.\",\"enabled\":true},{\"templateCode\":\"EXTERNAL_LEAD_INSTANT_ALERT\",\"name\":\"Instant Notification on External Integration Lead\",\"triggerEvent\":\"LEAD_CREATED\",\"actionType\":\"SEND_NOTIFICATION\",\"filterConditionsJson\":\"tenantIntegrationId != null\",\"actionPayloadJson\":\"{\\\"title\\\":\\\"New External Lead Received\\\",\\\"channel\\\":\\\"COMPANY_CHAT\\\",\\\"priority\\\":\\\"HIGH\\\"}\",\"description\":\"Sends an instant alert when a lead is ingested from Meta Lead Ads, IndiaMART, TradeIndia, or Webhooks.\",\"enabled\":true},{\"templateCode\":\"LEAD_QUALIFIED_QUOTE_TASK\",\"name\":\"Prepare Quotation on Lead Qualified\",\"triggerEvent\":\"LEAD_STATUS_CHANGED\",\"actionType\":\"CREATE_TASK\",\"filterConditionsJson\":\"isQualified == true\",\"actionPayloadJson\":\"{\\\"taskTitle\\\":\\\"Prepare & Send Commercial Quotation\\\",\\\"taskType\\\":\\\"PROPOSAL\\\",\\\"priority\\\":\\\"MEDIUM\\\",\\\"dueOffsetHours\\\":24}\",\"description\":\"Creates a quotation preparation task as soon as a lead is marked Qualified.\",\"enabled\":false}]";
    }

    private List<SystemCrmDefaultConfigDto.StarterTemplateDto> parseStarterTemplates(String json) {
        if (json == null || json.isBlank() || objectMapper == null) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<SystemCrmDefaultConfigDto.StarterTemplateDto>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse starter templates JSON: {}", e.getMessage());
            return Collections.emptyList();
        }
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
                .starterTemplates(parseStarterTemplates(config.getStarterTemplatesJson()))
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    private void seedStarterAutomationTemplatesIfEmpty(UUID companyId, SystemCrmDefaultConfig globalDefaults) {
        if (automationRuleRepository == null || automationActionRepository == null) {
            return;
        }
        try {
            if (!automationRuleRepository.findByCompanyIdAndIsDeletedFalse(companyId).isEmpty()) {
                return;
            }
            List<SystemCrmDefaultConfigDto.StarterTemplateDto> templates = parseStarterTemplates(globalDefaults.getStarterTemplatesJson());
            int order = 1;
            for (SystemCrmDefaultConfigDto.StarterTemplateDto tpl : templates) {
                if (!Boolean.TRUE.equals(tpl.getEnabled())) {
                    continue;
                }
                AutomationTrigger trigger = AutomationTrigger.valueOf(tpl.getTriggerEvent());
                AutomationActionType actionType = AutomationActionType.valueOf(tpl.getActionType());

                CrmAutomationRule rule = CrmAutomationRule.builder()
                        .ruleCode(tpl.getTemplateCode())
                        .ruleName(tpl.getName())
                        .description(tpl.getDescription())
                        .triggerEvent(trigger)
                        .entityType("LEAD")
                        .filterConditionsJson(tpl.getFilterConditionsJson())
                        .executionOrder(order * 10)
                        .isActive(true)
                        .build();
                rule.setCompanyId(companyId);
                CrmAutomationRule savedRule = automationRuleRepository.save(rule);

                CrmAutomationAction action = CrmAutomationAction.builder()
                        .ruleId(savedRule.getId())
                        .actionOrder(1)
                        .actionType(actionType)
                        .actionPayloadJson(tpl.getActionPayloadJson())
                        .delayMinutes(0)
                        .build();
                action.setCompanyId(companyId);
                automationActionRepository.save(action);
                order++;
            }
        } catch (Exception e) {
            log.warn("Could not seed starter automation templates for company [{}]: {}", companyId, e.getMessage());
        }
    }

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

        if (setting.getDefaultPipelineId() != null) existing.setDefaultPipelineId(setting.getDefaultPipelineId());
        if (setting.getDefaultLeadSourceId() != null) existing.setDefaultLeadSourceId(setting.getDefaultLeadSourceId());
        if (setting.getAutoAssignLeads() != null) existing.setAutoAssignLeads(setting.getAutoAssignLeads());
        if (setting.getRoundRobinStrategy() != null) existing.setRoundRobinStrategy(setting.getRoundRobinStrategy());
        if (setting.getQuotationValidityDays() != null) existing.setQuotationValidityDays(setting.getQuotationValidityDays());
        if (setting.getRequireDiscountApproval() != null) existing.setRequireDiscountApproval(setting.getRequireDiscountApproval());
        if (setting.getDiscountApprovalThreshold() != null) existing.setDiscountApprovalThreshold(setting.getDiscountApprovalThreshold());
        if (setting.getEnableDeduplication() != null) existing.setEnableDeduplication(setting.getEnableDeduplication());
        if (setting.getDedupMatchFields() != null) existing.setDedupMatchFields(setting.getDedupMatchFields());
        if (setting.getBaseCurrency() != null) existing.setBaseCurrency(setting.getBaseCurrency());
        if (setting.getBusinessHoursStart() != null) existing.setBusinessHoursStart(setting.getBusinessHoursStart());
        if (setting.getBusinessHoursEnd() != null) existing.setBusinessHoursEnd(setting.getBusinessHoursEnd());
        if (setting.getWorkingDays() != null) existing.setWorkingDays(setting.getWorkingDays());
        if (setting.getSlaFirstResponseHours() != null) existing.setSlaFirstResponseHours(setting.getSlaFirstResponseHours());
        if (setting.getEnableAiScoring() != null) existing.setEnableAiScoring(setting.getEnableAiScoring());
        if (setting.getDefaultOwnerUserId() != null) existing.setDefaultOwnerUserId(setting.getDefaultOwnerUserId());
        if (setting.getDefaultRoundRobinPoolId() != null) existing.setDefaultRoundRobinPoolId(setting.getDefaultRoundRobinPoolId());
        if (setting.getLeadQualificationScoreThreshold() != null) existing.setLeadQualificationScoreThreshold(setting.getLeadQualificationScoreThreshold());
        if (setting.getAutoConvertOnApproval() != null) existing.setAutoConvertOnApproval(setting.getAutoConvertOnApproval());

        return companySettingRepository.save(existing);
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
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        List<CrmLeadSource> list = leadSourceRepository.findByCompanyIdAndIsDeletedFalseAndIsActiveTrue(companyId);
        if (list.isEmpty()) {
            list = seedDefaultLeadSources(companyId);
        }
        return list;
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
}

