package com.erp.crm.modules.lead.service.serviceImpl;

import com.erp.crm.common.exception.BusinessValidationException;
import com.erp.crm.common.exception.ConflictException;
import com.erp.crm.common.exception.ResourceNotFoundException;
import com.erp.crm.common.util.PhoneUtils;
import com.erp.crm.common.util.TenantUtils;
import com.erp.crm.modules.account.entity.CrmAccount;
import com.erp.crm.modules.account.entity.CrmContact;
import com.erp.crm.modules.account.enums.AccountTier;
import com.erp.crm.modules.account.enums.AccountType;
import com.erp.crm.modules.account.enums.BusinessType;
import com.erp.crm.modules.account.enums.DecisionMakerRole;
import com.erp.crm.modules.account.repository.CrmAccountRepository;
import com.erp.crm.modules.account.repository.CrmContactRepository;
import com.erp.crm.modules.lead.dto.request.*;
import com.erp.crm.modules.lead.dto.response.LeadConvertResponse;
import com.erp.crm.modules.lead.dto.response.LeadResponse;
import com.erp.crm.modules.lead.entity.*;
import com.erp.crm.modules.lead.enums.LeadRating;
import com.erp.crm.modules.lead.enums.LeadStage;
import com.erp.crm.modules.lead.mapper.LeadMapper;
import com.erp.crm.modules.lead.repository.*;
import com.erp.crm.modules.lead.service.CrmLeadService;
import com.erp.crm.modules.pipeline.entity.CrmOpportunity;
import com.erp.crm.modules.pipeline.entity.CrmSalesPipeline;
import com.erp.crm.modules.pipeline.enums.OpportunityDealStatus;
import com.erp.crm.modules.pipeline.enums.OpportunityDealType;
import com.erp.crm.modules.pipeline.repository.CrmOpportunityRepository;
import com.erp.crm.modules.pipeline.repository.CrmPipelineStageRepository;
import com.erp.crm.modules.pipeline.repository.CrmSalesPipelineRepository;
import com.erp.crm.modules.setting.entity.CrmLeadSource;
import com.erp.crm.modules.setting.entity.CrmLeadStatus;
import com.erp.crm.modules.setting.repository.CrmLeadSourceRepository;
import com.erp.crm.modules.setting.repository.CrmLeadStatusRepository;
import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.automation.service.RoundRobinAssignmentService;
import com.erp.crm.modules.campaign.entity.CrmCampaign;
import com.erp.crm.modules.campaign.repository.CrmCampaignRepository;
import com.erp.crm.modules.integration.entity.IntegrationProviderEntity;
import com.erp.crm.modules.integration.entity.TenantIntegrationEntity;
import com.erp.crm.modules.integration.enums.IntegrationProviderCode;
import com.erp.crm.modules.integration.repository.IntegrationProviderRepository;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import com.erp.crm.modules.pipeline.service.CrmPipelineService;
import com.erp.crm.modules.setting.entity.CrmCompanySetting;
import com.erp.crm.modules.setting.service.CrmSettingService;
import com.erp.crm.modules.workflow.client.CrmWorkflowClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CrmLeadServiceImpl implements CrmLeadService {

    private final CrmLeadRepository leadRepository;
    private final CrmLeadProductInterestRepository productInterestRepository;
    private final CrmLeadTagMappingRepository tagMappingRepository;
    private final CrmLeadAssignmentHistoryRepository assignmentHistoryRepository;
    private final CrmLeadMergeHistoryRepository mergeHistoryRepository;
    private final CrmLeadScoreLogRepository scoreLogRepository;
    private final CrmLeadStatusRepository statusRepository;
    private final CrmLeadSourceRepository sourceRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmContactRepository contactRepository;
    private final CrmOpportunityRepository opportunityRepository;
    private final CrmSalesPipelineRepository pipelineRepository;
    private final CrmPipelineStageRepository stageRepository;
    private final LeadMapper leadMapper;
    private final com.erp.crm.modules.automation.service.CrmAutomationEvaluatorService automationEvaluatorService;

    @Autowired(required = false)
    private CrmWorkflowClient workflowClient;

    @Autowired(required = false)
    private CrmSettingService settingService;

    @Autowired(required = false)
    private CrmPipelineService pipelineService;

    @Autowired(required = false)
    private RoundRobinAssignmentService roundRobinAssignmentService;

    @Autowired(required = false)
    private TenantIntegrationEntityRepository tenantIntegrationRepository;

    @Autowired(required = false)
    private IntegrationProviderRepository integrationProviderRepository;

    @Autowired(required = false)
    private CrmCampaignRepository campaignRepository;

    @Autowired(required = false)
    private org.springframework.web.client.RestClient restClient;

    @Autowired(required = false)
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Override
    public LeadResponse createLead(LeadCreateRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        log.info("Creating Lead for companyId: {}, name: {}", companyId, request.getFirstName());

        String normalizedPhone = PhoneUtils.normalizePhone(request.getPhone());
        String normalizedEmail = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : null;

        // Check deduplication
        if (normalizedPhone != null) {
            leadRepository.findByCompanyIdAndNormalizedPhoneAndIsDeletedFalse(companyId, normalizedPhone)
                    .ifPresent(existing -> log.warn("Possible duplicate lead with phone: {}", normalizedPhone));
        }

        CrmLead lead = leadMapper.toEntity(request);
        lead.setCompanyId(companyId);
        lead.setLeadCode(generateLeadCode());
        lead.setNormalizedPhone(normalizedPhone);
        lead.setNormalizedEmail(normalizedEmail);

        String displayName = (request.getFirstName() + " "
                + (request.getLastName() != null ? request.getLastName() : "")).trim();
        lead.setDisplayName(displayName);

        // Ensure tenant defaults (statuses, sources, company settings) exist before lead creation
        if (settingService != null) {
            settingService.ensureTenantDefaultsInitialized(companyId);
        }
        CrmCompanySetting companySetting = settingService != null
                ? settingService.getCompanySetting(companyId)
                : null;

        // Apply default lead source if omitted
        if (lead.getLeadSourceId() == null && companySetting != null && companySetting.getDefaultLeadSourceId() != null) {
            lead.setLeadSourceId(companySetting.getDefaultLeadSourceId());
        }

        // Resolve or default lead status
        if (lead.getLeadStatusId() == null) {
            CrmLeadStatus defaultStatus = statusRepository.findByCompanyIdAndIsDefaultTrueAndIsDeletedFalse(companyId)
                    .orElse(null);
            if (defaultStatus != null) {
                lead.setLeadStatusId(defaultStatus.getId());
            }
        }

        // Calculate initial lead score
        int score = calculateLeadScore(lead,
                request.getInquiredProducts() != null && !request.getInquiredProducts().isEmpty());
        lead.setLeadScore(score);
        lead.setScoreGrade(score >= 75 ? LeadRating.HOT : (score >= 40 ? LeadRating.WARM : LeadRating.COLD));
        if (Boolean.TRUE.equals(request.getAutoQualify())) {
            lead.setIsQualified(true);
            lead.setLeadStage(LeadStage.SQL);
        } else {
            lead.setLeadStage(LeadStage.RAW);
        }

        // Apply first-touch SLA follow-up date if not specified
        if (lead.getNextFollowUpDate() == null) {
            int slaHours = (companySetting != null && companySetting.getSlaFirstResponseHours() != null
                    && companySetting.getSlaFirstResponseHours() > 0)
                    ? companySetting.getSlaFirstResponseHours()
                    : 4;
            lead.setNextFollowUpDate(LocalDateTime.now().plusHours(slaHours));
        }

        UUID currentUserId = TenantUtils.getCurrentUserId();
        String initialAssignmentMethod = "CREATION_ASSIGN";
        String initialAssignmentReason = "Initial assignment on lead creation";
        if (lead.getOwnerUserId() == null) {
            UUID assignedOwner = null;
            UUID targetPoolId = request.getRoutingPoolId() != null
                    ? request.getRoutingPoolId()
                    : (companySetting != null && Boolean.TRUE.equals(companySetting.getAutoAssignLeads())
                            ? companySetting.getDefaultRoundRobinPoolId()
                            : null);
            boolean attemptedRoundRobin = false;
            if (targetPoolId != null && roundRobinAssignmentService != null) {
                attemptedRoundRobin = true;
                try {
                    assignedOwner = roundRobinAssignmentService
                            .getNextAssignee(companyId, targetPoolId)
                            .orElse(null);
                    if (assignedOwner != null) {
                        initialAssignmentMethod = "ROUND_ROBIN";
                        initialAssignmentReason = "Auto-assigned via Round-Robin pool " + targetPoolId;
                    } else {
                        log.warn("Round-robin pool [{}] for company [{}] returned no active/available assignee (inactive, empty members, or daily capacity reached); falling back to defaultOwnerUserId/currentUserId.",
                                targetPoolId, companyId);
                    }
                } catch (Exception e) {
                    log.warn("Round-robin pool [{}] assignment failed for company [{}]: {}; falling back to defaultOwnerUserId/currentUserId.",
                            targetPoolId, companyId, e.getMessage());
                }
            }
            if (assignedOwner == null && companySetting != null && companySetting.getDefaultOwnerUserId() != null) {
                assignedOwner = companySetting.getDefaultOwnerUserId();
                initialAssignmentMethod = "DEFAULT_OWNER";
                initialAssignmentReason = attemptedRoundRobin
                        ? "Fallback to company defaultOwnerUserId after Round-Robin pool returned no assignee"
                        : "Assigned to company defaultOwnerUserId";
            }
            if (assignedOwner == null && currentUserId != null) {
                assignedOwner = currentUserId;
                initialAssignmentReason = attemptedRoundRobin
                        ? "Fallback to currentUserId after Round-Robin pool returned no assignee"
                        : "Initial assignment to creator";
            }
            if (assignedOwner == null) {
                log.warn("Lead [{}] for company [{}] created without an owner (targetPoolId={}, autoAssign={}, defaultOwnerUserId=null, currentUserId=null).",
                        lead.getLeadCode(), companyId, targetPoolId,
                        companySetting != null ? companySetting.getAutoAssignLeads() : null);
            }
            lead.setOwnerUserId(assignedOwner);
        }

        sanitizeLead(lead);

        CrmLead savedLead = leadRepository.save(lead);

        // Save product interests
        if (request.getInquiredProducts() != null) {
            for (LeadCreateRequest.ProductInterestRequest prod : request.getInquiredProducts()) {
                CrmLeadProductInterest interest = CrmLeadProductInterest.builder()
                        .leadId(savedLead.getId())
                        .productId(prod.getProductId())
                        .productName(truncate(prod.getProductName(), 255))
                        .productCode(truncate(prod.getProductCode(), 100))
                        .quantity(prod.getQuantity())
                        .uom(prod.getUom() != null ? truncate(prod.getUom(), 50) : "PCS")
                        .estimatedBudget(prod.getEstimatedBudget())
                        .specifications(prod.getSpecifications())
                        .build();
                interest.setCompanyId(companyId);
                productInterestRepository.save(interest);
            }
        }

        // Save tag mappings
        if (request.getTagIds() != null) {
            for (UUID tagId : request.getTagIds()) {
                CrmLeadTagMapping mapping = CrmLeadTagMapping.builder()
                        .companyId(companyId)
                        .leadId(savedLead.getId())
                        .tagId(tagId)
                        .build();
                tagMappingRepository.save(mapping);
            }
        }

        // Initial assignment history
        if (savedLead.getOwnerUserId() != null) {
            assignmentHistoryRepository.save(CrmLeadAssignmentHistory.builder()
                    .companyId(companyId)
                    .leadId(savedLead.getId())
                    .toUserId(savedLead.getOwnerUserId())
                    .assignedByUserId(currentUserId)
                    .assignmentMethod(initialAssignmentMethod)
                    .reason(initialAssignmentReason)
                    .build());
        }

        // Trigger automation evaluation for LEAD_CREATED
        if (automationEvaluatorService != null) {
            try {
                automationEvaluatorService.evaluateAndExecute(companyId,
                        com.erp.crm.modules.automation.enums.AutomationTrigger.LEAD_CREATED,
                        savedLead, savedLead.getId(), "LEAD");
            } catch (Exception e) {
                log.warn("Automation execution failed for new lead [{}]: {}", savedLead.getId(), e.getMessage());
            }
        }

        if (workflowClient != null) {
            java.util.Map<String, Object> payload = buildLeadEventPayload(savedLead);
            workflowClient.publishDomainEvent(
                    companyId,
                    "LEAD_CREATED",
                    "LEAD",
                    savedLead.getId() != null ? savedLead.getId().toString() : null,
                    savedLead.getLeadCode(),
                    payload
            );
        }

        return enrichResponse(savedLead);
    }

    @Override
    @Transactional(readOnly = true)
    public LeadResponse getLeadById(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found with id: " + id));
        return enrichResponse(lead);
    }

    private static final Map<String, String> LEAD_SORT_FIELD_MAPPING = Map.ofEntries(
            Map.entry("date", "createdAt"),
            Map.entry("createddate", "createdAt"),
            Map.entry("createdat", "createdAt"),
            Map.entry("updateddate", "updatedAt"),
            Map.entry("updatedat", "updatedAt"),
            Map.entry("company", "organizationName"),
            Map.entry("companyname", "organizationName"),
            Map.entry("organizationname", "organizationName"),
            Map.entry("contact", "displayName"),
            Map.entry("name", "displayName"),
            Map.entry("displayname", "displayName"),
            Map.entry("value", "annualRevenue"),
            Map.entry("annualrevenue", "annualRevenue"),
            Map.entry("score", "leadScore"),
            Map.entry("leadscore", "leadScore"),
            Map.entry("rating", "scoreGrade"),
            Map.entry("scoregrade", "scoreGrade"),
            Map.entry("stage", "leadStage"),
            Map.entry("leadstage", "leadStage"),
            Map.entry("code", "leadCode"),
            Map.entry("leadcode", "leadCode"),
            Map.entry("followupdate", "nextFollowUpDate"),
            Map.entry("nextfollowupdate", "nextFollowUpDate"));

    private static final Set<String> VALID_LEAD_ENTITY_FIELDS = Set.of(
            "id", "companyId", "leadCode", "salutation", "firstName", "lastName", "displayName",
            "email", "normalizedEmail", "phone", "normalizedPhone", "alternatePhone", "website",
            "organizationName", "designation", "industry", "annualRevenue", "companySize",
            "gstin", "pan", "addressLine1", "addressLine2", "city", "state", "stateCode", "postalCode", "country",
            "leadSourceId", "leadStatusId", "leadStage", "leadScore", "scoreGrade", "isQualified",
            "qualifiedAt", "qualifiedByUserId", "ownerUserId", "assignedTeamId", "assignedAt",
            "lastContactedAt", "nextFollowUpDate", "isConverted", "convertedAt", "convertedByUserId",
            "convertedAccountId", "convertedContactId", "convertedOpportunityId", "isLost",
            "lostReasonId", "lostDetails", "lostAt", "isRecycled", "recycledAt", "isDuplicate",
            "primaryLeadId", "dedupFingerprint", "consentGiven", "consentTimestamp", "consentSource",
            "optOutEmail", "optOutWhatsapp", "optOutSms", "optOutCall", "createdAt", "updatedAt", "isDeleted");

    private Pageable sanitizeLeadPageable(Pageable pageable) {
        if (pageable == null) {
            return PageRequest.of(0, 15, Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        if (pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                    Sort.by(Sort.Direction.DESC, "createdAt"));
        }

        List<Sort.Order> sanitizedOrders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String property = order.getProperty();
            if (property == null || property.isBlank()) {
                continue;
            }
            String lower = property.trim().toLowerCase();
            String mapped = LEAD_SORT_FIELD_MAPPING.getOrDefault(lower, property.trim());

            if (!VALID_LEAD_ENTITY_FIELDS.contains(mapped)) {
                log.warn("Invalid sort property '{}' passed for CrmLead; falling back to 'createdAt'", property);
                mapped = "createdAt";
            }
            sanitizedOrders.add(new Sort.Order(order.getDirection(), mapped, order.getNullHandling()));
        }

        Sort sanitizedSort = sanitizedOrders.isEmpty()
                ? Sort.by(Sort.Direction.DESC, "createdAt")
                : Sort.by(sanitizedOrders);

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sanitizedSort);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadResponse> getAllLeads(LeadFilterRequest filter, UUID requestCompanyId, Pageable pageable) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        Pageable sanitizedPageable = sanitizeLeadPageable(pageable);
        Specification<CrmLead> spec = buildSpecification(companyId, filter);
        Page<CrmLead> page = leadRepository.findAll(spec, sanitizedPageable);
        List<LeadResponse> enriched = enrichResponses(page.getContent());
        return new org.springframework.data.domain.PageImpl<>(enriched, sanitizedPageable, page.getTotalElements());
    }

    @Override
    public LeadResponse updateLead(UUID id, LeadUpdateRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found with id: " + id));

        leadMapper.updateEntityFromRequest(request, lead);
        if (request.getPhone() != null) {
            lead.setNormalizedPhone(PhoneUtils.normalizePhone(request.getPhone()));
        }
        if (request.getEmail() != null) {
            String normEmail = request.getEmail().trim().toLowerCase();
            lead.setNormalizedEmail(normEmail.length() > 255 ? normEmail.substring(0, 255) : normEmail);
        }
        String first = lead.getFirstName() != null ? lead.getFirstName() : "";
        String last = lead.getLastName() != null ? lead.getLastName() : "";
        lead.setDisplayName((first + " " + last).trim());

        sanitizeLead(lead);

        CrmLead updated = leadRepository.save(lead);
        return enrichResponse(updated);
    }

    @Override
    public LeadResponse updateLeadStatus(UUID id, LeadStatusUpdateRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found with id: " + id));

        CrmLeadStatus newStatus = statusRepository
                .findByCompanyIdAndIdAndIsDeletedFalse(companyId, request.getStatusId())
                .orElseThrow(() -> new ResourceNotFoundException("Lead status not found: " + request.getStatusId()));

        lead.setLeadStatusId(newStatus.getId());
        if ("QUALIFIED".equals(newStatus.getStatusCategory().name())) {
            lead.setIsQualified(true);
            lead.setQualifiedAt(LocalDateTime.now());
            lead.setQualifiedByUserId(TenantUtils.getCurrentUserId());
            lead.setLeadStage(LeadStage.SQL);
        } else if ("CONVERTED".equals(newStatus.getStatusCategory().name())) {
            lead.setIsConverted(true);
            lead.setConvertedAt(LocalDateTime.now());
        } else if ("UNQUALIFIED".equals(newStatus.getStatusCategory().name())) {
            lead.setIsLost(true);
            lead.setLostAt(LocalDateTime.now());
            lead.setLostReasonId(request.getReasonId());
            lead.setLostDetails(request.getNotes());
        }

        CrmLead updatedLead = leadRepository.save(lead);

        // Trigger automation evaluation for LEAD_STATUS_CHANGED
        if (automationEvaluatorService != null) {
            try {
                automationEvaluatorService.evaluateAndExecute(companyId,
                        com.erp.crm.modules.automation.enums.AutomationTrigger.LEAD_STATUS_CHANGED,
                        updatedLead, updatedLead.getId(), "LEAD");
            } catch (Exception e) {
                log.warn("Automation execution failed on lead status change [{}]: {}", updatedLead.getId(),
                        e.getMessage());
            }
        }

        if (workflowClient != null && "QUALIFIED".equals(newStatus.getStatusCategory().name())) {
            java.util.Map<String, Object> qualifiedPayload = buildLeadEventPayload(updatedLead);
            qualifiedPayload.put("status", "QUALIFIED");
            workflowClient.publishDomainEvent(
                    companyId,
                    "LEAD_QUALIFIED",
                    "LEAD",
                    updatedLead.getId() != null ? updatedLead.getId().toString() : null,
                    updatedLead.getLeadCode(),
                    qualifiedPayload
            );
        }

        return enrichResponse(updatedLead);
    }

    private java.util.Map<String, Object> buildLeadEventPayload(CrmLead lead) {
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        String idStr = lead.getId() != null ? lead.getId().toString() : null;
        String ownerStr = lead.getOwnerUserId() != null ? lead.getOwnerUserId().toString() : null;
        String sourceVal = null;
        if (lead.getLeadSourceId() != null) {
            sourceVal = sourceRepository.findByCompanyIdAndIdAndIsDeletedFalse(lead.getCompanyId(), lead.getLeadSourceId())
                    .map(src -> src.getSourceCode() != null && !src.getSourceCode().isBlank() ? src.getSourceCode() : src.getSourceName())
                    .orElse(null);
        }
        if (sourceVal == null || sourceVal.isBlank()) {
            sourceVal = lead.getUtmSource();
        }
        if (sourceVal != null) {
            String upper = sourceVal.trim().toUpperCase();
            if ("META_ADS".equals(upper) || "FACEBOOK".equals(upper)) {
                sourceVal = (lead.getUtmSource() != null && lead.getUtmSource().toLowerCase().contains("instagram"))
                        ? "INSTAGRAM"
                        : "FACEBOOK_LEAD_ADS";
            } else if ("CUSTOM_WEBHOOK".equals(upper)) {
                sourceVal = "WEBHOOK";
            } else if ("WEBSITE".equals(upper)) {
                sourceVal = "WEBSITE_FORM";
            } else {
                sourceVal = upper;
            }
        }
        payload.put("documentId", idStr);
        payload.put("documentNumber", lead.getLeadCode());
        payload.put("leadId", idStr);
        payload.put("leadNumber", lead.getLeadCode());
        payload.put("name", lead.getDisplayName());
        payload.put("fullName", lead.getDisplayName());
        payload.put("firstName", lead.getFirstName());
        payload.put("lastName", lead.getLastName());
        payload.put("leadName", lead.getDisplayName());
        payload.put("customerName", lead.getDisplayName());
        payload.put("email", lead.getEmail());
        payload.put("phone", lead.getPhone());
        payload.put("companyName", lead.getOrganizationName());
        payload.put("leadScore", lead.getLeadScore());
        payload.put("score", lead.getLeadScore());
        payload.put("scoreGrade", lead.getScoreGrade() != null ? lead.getScoreGrade().name() : null);
        payload.put("source", sourceVal);
        payload.put("sourceName", sourceVal);
        payload.put("assignedTo", ownerStr);
        payload.put("ownerId", ownerStr);
        payload.put("ownerUserId", ownerStr);
        return payload;
    }

    @Override
    public LeadResponse assignLead(UUID id, LeadAssignRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        if (request == null) {
            throw new BusinessValidationException("Assignment request data is required");
        }

        UUID effectivePoolId = request.getEffectivePoolId();
        if (request.getTargetUserId() == null && effectivePoolId == null) {
            throw new BusinessValidationException("Either Target User ID or Round-Robin Pool ID is required");
        }

        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found with id: " + id));

        UUID resolvedUserId;
        String assignmentMethod;
        if (request.getTargetUserId() != null) {
            resolvedUserId = request.getTargetUserId();
            assignmentMethod = "MANUAL";
        } else {
            if (roundRobinAssignmentService == null) {
                throw new BusinessValidationException("Round-Robin assignment service is not available");
            }
            resolvedUserId = roundRobinAssignmentService.getNextAssignee(companyId, effectivePoolId)
                    .orElseThrow(() -> new BusinessValidationException(
                            "Selected Round-Robin pool has no active available members"));
            assignmentMethod = "ROUND_ROBIN";
        }

        UUID fromUser = lead.getOwnerUserId();
        lead.setOwnerUserId(resolvedUserId);
        lead.setAssignedAt(LocalDateTime.now());

        assignmentHistoryRepository.save(CrmLeadAssignmentHistory.builder()
                .companyId(companyId)
                .leadId(lead.getId())
                .fromUserId(fromUser)
                .toUserId(resolvedUserId)
                .assignedByUserId(TenantUtils.getCurrentUserId())
                .assignmentMethod(assignmentMethod)
                .reason(request.getReason())
                .build());

        return enrichResponse(leadRepository.save(lead));
    }

    @Override
    public LeadResponse mergeLeads(LeadMergeRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead primaryLead = leadRepository
                .findByCompanyIdAndIdAndIsDeletedFalse(companyId, request.getPrimaryLeadId())
                .orElseThrow(
                        () -> new ResourceNotFoundException("Primary lead not found: " + request.getPrimaryLeadId()));

        for (UUID dupId : request.getDuplicateLeadIds()) {
            CrmLead dupLead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, dupId)
                    .orElseThrow(() -> new ResourceNotFoundException("Duplicate lead not found: " + dupId));

            dupLead.setIsDuplicate(true);
            dupLead.setPrimaryLeadId(primaryLead.getId());
            dupLead.setIsDeleted(true);
            leadRepository.save(dupLead);

            mergeHistoryRepository.save(CrmLeadMergeHistory.builder()
                    .companyId(companyId)
                    .primaryLeadId(primaryLead.getId())
                    .mergedLeadId(dupId)
                    .mergedLeadSnapshotJson(
                            "{\"code\":\"" + dupLead.getLeadCode() + "\",\"phone\":\"" + dupLead.getPhone() + "\"}")
                    .mergedByUserId(TenantUtils.getCurrentUserId())
                    .mergeReason(request.getMergeReason())
                    .build());
        }

        return enrichResponse(primaryLead);
    }

    @Override
    public LeadConvertResponse convertLead(UUID id, LeadConvertRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));

        if (Boolean.TRUE.equals(lead.getIsConverted())) {
            UUID targetCompanyId = companyId != null ? companyId : lead.getCompanyId();

            boolean hasActiveConvertedAccount = lead.getConvertedAccountId() != null &&
                    (targetCompanyId != null
                            ? accountRepository.findByCompanyIdAndIdAndIsDeletedFalse(targetCompanyId, lead.getConvertedAccountId()).isPresent()
                            : accountRepository.findById(lead.getConvertedAccountId()).filter(a -> !Boolean.TRUE.equals(a.getIsDeleted())).isPresent());

            boolean hasActiveConvertedContact = lead.getConvertedContactId() != null &&
                    (targetCompanyId != null
                            ? contactRepository.findByCompanyIdAndIdAndIsDeletedFalse(targetCompanyId, lead.getConvertedContactId()).isPresent()
                            : contactRepository.findById(lead.getConvertedContactId()).filter(c -> !Boolean.TRUE.equals(c.getIsDeleted())).isPresent());

            boolean hasActiveConvertedOpportunity = lead.getConvertedOpportunityId() != null &&
                    (targetCompanyId != null
                            ? opportunityRepository.findByCompanyIdAndIdAndIsDeletedFalse(targetCompanyId, lead.getConvertedOpportunityId()).isPresent()
                            : opportunityRepository.findById(lead.getConvertedOpportunityId()).filter(o -> !Boolean.TRUE.equals(o.getIsDeleted())).isPresent());

            if (hasActiveConvertedAccount || hasActiveConvertedContact || hasActiveConvertedOpportunity) {
                throw new ConflictException("Lead has already been converted.");
            }

            log.info("Resetting stale conversion state for lead id: {} as previously converted records are missing or soft-deleted", id);
            lead.setConvertedAccountId(null);
            lead.setConvertedContactId(null);
            lead.setConvertedOpportunityId(null);
            lead.setConvertedAt(null);
            lead.setConvertedByUserId(null);
            lead.setIsConverted(false);
        }

        UUID accountId = null;
        String accountCode = null;
        if (Boolean.TRUE.equals(request.getCreateAccount())) {
            String accName = request.getAccountName() != null && !request.getAccountName().isBlank()
                    ? request.getAccountName()
                    : (lead.getOrganizationName() != null ? lead.getOrganizationName() : lead.getDisplayName());
            accountCode = "ACC-" + LocalDate.now().getYear() + "-" + ThreadLocalRandom.current().nextInt(10000, 99999);
            CrmAccount account = CrmAccount.builder()
                    .accountCode(accountCode)
                    .accountName(accName)
                    .accountType(AccountType.PROSPECT)
                    .industry(lead.getIndustry())
                    .businessType(BusinessType.PVT_LTD)
                    .tier(AccountTier.TIER_2)
                    .gstin(lead.getGstin())
                    .pan(lead.getPan())
                    .phone(lead.getPhone())
                    .email(lead.getEmail())
                    .ownerUserId(lead.getOwnerUserId())
                    .isActive(true)
                    .build();
            account.setCompanyId(companyId);
            CrmAccount savedAccount = accountRepository.save(account);
            accountId = savedAccount.getId();
        }

        // Create Contact
        String contactCode = "CON-" + LocalDate.now().getYear() + "-"
                + ThreadLocalRandom.current().nextInt(10000, 99999);
        CrmContact contact = CrmContact.builder()
                .accountId(accountId)
                .contactCode(contactCode)
                .salutation(lead.getSalutation())
                .firstName(lead.getFirstName())
                .lastName(lead.getLastName())
                .displayName(lead.getDisplayName())
                .designation(lead.getDesignation())
                .email(lead.getEmail())
                .normalizedEmail(lead.getNormalizedEmail())
                .phone(lead.getPhone())
                .normalizedPhone(lead.getNormalizedPhone())
                .isPrimaryContact(true)
                .decisionMakerRole(DecisionMakerRole.DECISION_MAKER)
                .ownerUserId(lead.getOwnerUserId())
                .isActive(true)
                .build();
        contact.setCompanyId(companyId);
        CrmContact savedContact = contactRepository.save(contact);

        // Optionally create Opportunity
        UUID oppId = null;
        String oppCode = null;
        if (Boolean.TRUE.equals(request.getCreateOpportunity())) {
            if (pipelineService != null) {
                pipelineService.ensureDefaultPipelineInitialized(companyId);
            }
            oppCode = "OPP-" + LocalDate.now().getYear() + "-" + ThreadLocalRandom.current().nextInt(10000, 99999);
            UUID pipelineId = request.getPipelineId();
            if (pipelineId == null) {
                pipelineId = pipelineRepository.findByCompanyIdAndIsDefaultTrueAndIsDeletedFalse(companyId)
                        .map(CrmSalesPipeline::getId)
                        .orElse(null);
            }
            UUID stageId = request.getStageId();
            if (stageId == null && pipelineId != null) {
                stageId = stageRepository.findByPipelineIdAndIsDeletedFalseOrderByStageOrderAsc(pipelineId)
                        .stream().findFirst().map(s -> s.getId()).orElse(null);
            }

            if (pipelineId != null && stageId != null) {
                CrmOpportunity opp = CrmOpportunity.builder()
                        .opportunityCode(oppCode)
                        .opportunityName(request.getOpportunityName() != null ? request.getOpportunityName()
                                : lead.getDisplayName() + " Deal")
                        .pipelineId(pipelineId)
                        .currentStageId(stageId)
                        .accountId(accountId)
                        .primaryContactId(savedContact.getId())
                        .originLeadId(lead.getId())
                        .dealValue(request.getDealValue() != null ? request.getDealValue() : java.math.BigDecimal.ZERO)
                        .expectedCloseDate(request.getExpectedCloseDate() != null ? request.getExpectedCloseDate()
                                : LocalDate.now().plusDays(30))
                        .ownerUserId(lead.getOwnerUserId())
                        .dealType(OpportunityDealType.NEW_BUSINESS)
                        .dealStatus(OpportunityDealStatus.OPEN)
                        .build();
                opp.setCompanyId(companyId);
                CrmOpportunity savedOpp = opportunityRepository.save(opp);
                oppId = savedOpp.getId();
            }
        }

        lead.setIsConverted(true);
        lead.setConvertedAt(LocalDateTime.now());
        lead.setConvertedByUserId(TenantUtils.getCurrentUserId());
        lead.setConvertedAccountId(accountId);
        lead.setConvertedContactId(savedContact.getId());
        lead.setConvertedOpportunityId(oppId);
        leadRepository.save(lead);

        if (workflowClient != null) {
            java.util.Map<String, Object> convertPayload = new java.util.HashMap<>();
            convertPayload.put("documentId", lead.getId() != null ? lead.getId().toString() : null);
            convertPayload.put("documentNumber", lead.getLeadCode());
            convertPayload.put("leadId", lead.getId() != null ? lead.getId().toString() : null);
            convertPayload.put("leadCode", lead.getLeadCode());
            convertPayload.put("leadName", lead.getDisplayName());
            convertPayload.put("title", request.getOpportunityName() != null ? request.getOpportunityName() : lead.getDisplayName() + " Deal");
            convertPayload.put("ownerId", lead.getOwnerUserId() != null ? lead.getOwnerUserId().toString() : null);
            convertPayload.put("email", lead.getEmail());
            convertPayload.put("accountId", accountId != null ? accountId.toString() : null);
            convertPayload.put("contactId", savedContact.getId() != null ? savedContact.getId().toString() : null);
            convertPayload.put("opportunityId", oppId != null ? oppId.toString() : null);
            convertPayload.put("opportunityCode", oppCode);
            convertPayload.put("amount", request.getDealValue() != null ? request.getDealValue() : java.math.BigDecimal.ZERO);
            convertPayload.put("status", "CONVERTED");
            workflowClient.publishDomainEvent(
                    companyId,
                    "LEAD_CONVERTED",
                    "LEAD",
                    lead.getId() != null ? lead.getId().toString() : null,
                    lead.getLeadCode(),
                    convertPayload
            );

            if (oppId != null) {
                java.util.Map<String, Object> oppPayload = new java.util.HashMap<>();
                oppPayload.put("documentId", oppId.toString());
                oppPayload.put("documentNumber", oppCode);
                oppPayload.put("opportunityCode", oppCode);
                oppPayload.put("opportunityName", request.getOpportunityName() != null ? request.getOpportunityName() : lead.getDisplayName() + " Deal");
                oppPayload.put("amount", request.getDealValue() != null ? request.getDealValue() : java.math.BigDecimal.ZERO);
                oppPayload.put("dealValue", request.getDealValue() != null ? request.getDealValue() : java.math.BigDecimal.ZERO);
                oppPayload.put("accountId", accountId != null ? accountId.toString() : null);
                oppPayload.put("originLeadId", lead.getId() != null ? lead.getId().toString() : null);
                oppPayload.put("status", "OPEN");
                workflowClient.publishDomainEvent(
                        companyId,
                        "OPPORTUNITY_CREATED",
                        "OPPORTUNITY",
                        oppId.toString(),
                        oppCode,
                        oppPayload
                );
            }
        }

        return LeadConvertResponse.builder()
                .leadId(lead.getId())
                .leadCode(lead.getLeadCode())
                .accountId(accountId)
                .accountCode(accountCode)
                .contactId(savedContact.getId())
                .contactCode(contactCode)
                .opportunityId(oppId)
                .opportunityCode(oppCode)
                .build();
    }

    @Override
    public void deleteLead(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmLead lead = leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found with id: " + id));
        lead.setIsDeleted(true);
        leadRepository.save(lead);
    }

    private int calculateLeadScore(CrmLead lead, boolean hasProducts) {
        int score = 0;
        if (lead.getEmail() != null && !lead.getEmail().isBlank())
            score += 15;
        if (lead.getPhone() != null && !lead.getPhone().isBlank())
            score += 20;
        if (lead.getOrganizationName() != null && !lead.getOrganizationName().isBlank())
            score += 15;
        if (lead.getGstin() != null && !lead.getGstin().isBlank())
            score += 20;
        if (lead.getAnnualRevenue() != null)
            score += 15;
        if (hasProducts)
            score += 15;
        return Math.min(score, 100);
    }

    private String generateLeadCode() {
        return "LD-" + LocalDate.now().getYear() + "-"
                + String.format("%05d", ThreadLocalRandom.current().nextInt(1, 99999));
    }

    private LeadResponse enrichResponse(CrmLead lead) {
        if (lead == null) {
            return null;
        }
        return enrichResponses(List.of(lead)).get(0);
    }

    private List<LeadResponse> enrichResponses(List<CrmLead> leads) {
        if (leads == null || leads.isEmpty()) {
            return Collections.emptyList();
        }

        Set<UUID> statusIds = new HashSet<>();
        Set<UUID> sourceIds = new HashSet<>();
        Set<UUID> integrationIds = new HashSet<>();
        Set<UUID> campaignIds = new HashSet<>();
        Set<UUID> accountIds = new HashSet<>();
        Set<UUID> contactIds = new HashSet<>();
        Set<UUID> oppIds = new HashSet<>();

        for (CrmLead l : leads) {
            if (l.getLeadStatusId() != null) statusIds.add(l.getLeadStatusId());
            if (l.getLeadSourceId() != null) sourceIds.add(l.getLeadSourceId());
            if (l.getTenantIntegrationId() != null) integrationIds.add(l.getTenantIntegrationId());
            if (l.getCampaignId() != null) campaignIds.add(l.getCampaignId());
            if (l.getConvertedAccountId() != null) accountIds.add(l.getConvertedAccountId());
            if (l.getConvertedContactId() != null) contactIds.add(l.getConvertedContactId());
            if (l.getConvertedOpportunityId() != null) oppIds.add(l.getConvertedOpportunityId());
        }

        Map<UUID, CrmLeadStatus> statusMap = new HashMap<>();
        if (!statusIds.isEmpty()) {
            statusRepository.findAllById(statusIds).forEach(s -> statusMap.put(s.getId(), s));
        }

        Map<UUID, CrmLeadSource> sourceMap = new HashMap<>();
        if (!sourceIds.isEmpty()) {
            sourceRepository.findAllById(sourceIds).forEach(s -> sourceMap.put(s.getId(), s));
        }

        Map<UUID, TenantIntegrationEntity> integrationMap = new HashMap<>();
        if (!integrationIds.isEmpty() && tenantIntegrationRepository != null) {
            tenantIntegrationRepository.findAllById(integrationIds).forEach(i -> integrationMap.put(i.getId(), i));
        }

        Map<IntegrationProviderCode, String> providerDisplayMap = new EnumMap<>(IntegrationProviderCode.class);
        if (!integrationMap.isEmpty() && integrationProviderRepository != null) {
            integrationProviderRepository.findAll()
                    .forEach(p -> providerDisplayMap.put(p.getCode(), p.getDisplayName()));
        }

        Map<UUID, CrmCampaign> campaignMap = new HashMap<>();
        if (!campaignIds.isEmpty() && campaignRepository != null) {
            campaignRepository.findAllById(campaignIds).forEach(c -> campaignMap.put(c.getId(), c));
        }

        Map<UUID, CrmAccount> accountMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            accountRepository.findAllById(accountIds).forEach(a -> accountMap.put(a.getId(), a));
        }

        Map<UUID, CrmContact> contactMap = new HashMap<>();
        if (!contactIds.isEmpty()) {
            contactRepository.findAllById(contactIds).forEach(c -> contactMap.put(c.getId(), c));
        }

        Map<UUID, CrmOpportunity> oppMap = new HashMap<>();
        if (!oppIds.isEmpty()) {
            opportunityRepository.findAllById(oppIds).forEach(o -> oppMap.put(o.getId(), o));
        }

        UUID currentUserId = CurrentUserContext.getUserId();
        String currentUserDisplay = CurrentUserContext.getUserFullName();
        if (currentUserDisplay == null || currentUserDisplay.isBlank()) {
            currentUserDisplay = CurrentUserContext.getUsername();
        }
        final String finalCurrentUserDisplay = currentUserDisplay;

        Set<UUID> ownerIds = new HashSet<>();
        UUID sampleCompanyId = null;
        for (CrmLead l : leads) {
            if (l.getOwnerUserId() != null) {
                ownerIds.add(l.getOwnerUserId());
            }
            if (sampleCompanyId == null && l.getCompanyId() != null) {
                sampleCompanyId = l.getCompanyId();
            }
        }
        boolean needsExternalOwnerLookup = ownerIds.stream()
                .anyMatch(uid -> !uid.equals(currentUserId) || finalCurrentUserDisplay == null || finalCurrentUserDisplay.isBlank());
        Map<UUID, String> ownerNameMap = needsExternalOwnerLookup
                ? resolveCompanyUserDisplayNames(sampleCompanyId)
                : Collections.emptyMap();

        List<LeadResponse> responses = new ArrayList<>(leads.size());
        for (CrmLead lead : leads) {
            LeadResponse response = leadMapper.toResponse(lead);

            if (lead.getLeadStatusId() != null && statusMap.containsKey(lead.getLeadStatusId())) {
                CrmLeadStatus s = statusMap.get(lead.getLeadStatusId());
                response.setLeadStatusName(s.getStatusName());
                response.setLeadStatusColor(s.getColorCode());
            }

            if (lead.getLeadSourceId() != null && sourceMap.containsKey(lead.getLeadSourceId())) {
                response.setLeadSourceName(sourceMap.get(lead.getLeadSourceId()).getSourceName());
            }

            if (lead.getTenantIntegrationId() != null && integrationMap.containsKey(lead.getTenantIntegrationId())) {
                TenantIntegrationEntity ti = integrationMap.get(lead.getTenantIntegrationId());
                IntegrationProviderCode code = ti.getProviderCode();
                if (code != null) {
                    response.setIntegrationProviderCode(code.name());
                    String friendlyName = providerDisplayMap.getOrDefault(code, friendlyProviderName(code));
                    if (ti.getIntegrationName() != null && !ti.getIntegrationName().isBlank()) {
                        response.setIntegrationDisplayName(friendlyName + " (" + ti.getIntegrationName() + ")");
                    } else {
                        response.setIntegrationDisplayName(friendlyName);
                    }
                    if (response.getLeadSourceName() == null || response.getLeadSourceName().isBlank()) {
                        response.setLeadSourceName(friendlyName);
                    }
                }
            }

            if (lead.getCampaignId() != null && campaignMap.containsKey(lead.getCampaignId())) {
                response.setCampaignName(campaignMap.get(lead.getCampaignId()).getCampaignName());
            } else if (lead.getUtmCampaign() != null && !lead.getUtmCampaign().isBlank()) {
                response.setCampaignName(lead.getUtmCampaign());
            }

            if (lead.getOwnerUserId() != null) {
                String resolvedOwnerName = ownerNameMap.get(lead.getOwnerUserId());
                if ((resolvedOwnerName == null || resolvedOwnerName.isBlank())
                        && lead.getOwnerUserId().equals(currentUserId)) {
                    resolvedOwnerName = currentUserDisplay;
                }
                if (resolvedOwnerName != null && !resolvedOwnerName.isBlank()) {
                    response.setOwnerUsername(resolvedOwnerName);
                }
            }

            if (lead.getConvertedAccountId() != null && accountMap.containsKey(lead.getConvertedAccountId())) {
                response.setConvertedAccountName(accountMap.get(lead.getConvertedAccountId()).getAccountName());
            }
            if (lead.getConvertedContactId() != null && contactMap.containsKey(lead.getConvertedContactId())) {
                response.setConvertedContactName(contactMap.get(lead.getConvertedContactId()).getDisplayName());
            }
            if (lead.getConvertedOpportunityId() != null && oppMap.containsKey(lead.getConvertedOpportunityId())) {
                response.setConvertedOpportunityName(oppMap.get(lead.getConvertedOpportunityId()).getOpportunityName());
            }

            List<CrmLeadProductInterest> interests = productInterestRepository
                    .findByCompanyIdAndLeadIdAndIsDeletedFalse(lead.getCompanyId(), lead.getId());
            response.setInquiredProducts(interests.stream().map(leadMapper::toProductInterestResponse).toList());
            responses.add(response);
        }
        return responses;
    }

    private Map<UUID, String> resolveCompanyUserDisplayNames(UUID companyId) {
        if (restClient == null || companyId == null) {
            return Collections.emptyMap();
        }
        try {
            var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (!(attrs instanceof org.springframework.web.context.request.ServletRequestAttributes servletAttrs)) {
                return Collections.emptyMap();
            }
            jakarta.servlet.http.HttpServletRequest httpReq = servletAttrs.getRequest();
            String authHeader = httpReq.getHeader("Authorization");
            String cookieHeader = httpReq.getHeader("Cookie");
            if ((authHeader == null || authHeader.isBlank()) && (cookieHeader == null || cookieHeader.isBlank())) {
                return Collections.emptyMap();
            }

            var reqSpec = restClient.get()
                    .uri("/api/sso/user/company/{companyId}?page=0&pageSize=200", companyId)
                    .header("X-Company-Id", companyId.toString());
            if (authHeader != null && !authHeader.isBlank()) {
                reqSpec = reqSpec.header("Authorization", authHeader);
            }
            if (cookieHeader != null && !cookieHeader.isBlank()) {
                reqSpec = reqSpec.header("Cookie", cookieHeader);
            }
            String body = reqSpec.retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return Collections.emptyMap();
            }
            com.fasterxml.jackson.databind.ObjectMapper mapper = objectMapper != null
                    ? objectMapper
                    : new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(body);
            com.fasterxml.jackson.databind.JsonNode dataNode = root.path("data");
            com.fasterxml.jackson.databind.JsonNode listNode = dataNode.isArray()
                    ? dataNode
                    : (dataNode.has("content") ? dataNode.get("content") : dataNode.path("users"));
            if (!listNode.isArray()) {
                return Collections.emptyMap();
            }

            Map<UUID, String> map = new HashMap<>();
            for (com.fasterxml.jackson.databind.JsonNode u : listNode) {
                String idStr = u.path("id").asText(null);
                if (idStr == null || idStr.isBlank()) {
                    continue;
                }
                try {
                    UUID uid = UUID.fromString(idStr.trim());
                    String fullName = u.path("fullName").asText("").trim();
                    String username = u.path("username").asText("").trim();
                    String email = u.path("email").asText("").trim();
                    String display = !fullName.isBlank() ? fullName : (!username.isBlank() ? username : email);
                    if (!display.isBlank()) {
                        map.put(uid, display);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            return map;
        } catch (Exception e) {
            log.debug("Non-blocking user display name lookup skipped for company [{}]: {}", companyId, e.getMessage());
            return Collections.emptyMap();
        }
    }

    private String friendlyProviderName(IntegrationProviderCode code) {
        if (code == null) return "Direct Inbound";
        return switch (code) {
            case FACEBOOK -> "Meta Lead Ads";
            case INDIAMART -> "IndiaMART Marketplace";
            case TRADEINDIA -> "TradeIndia Marketplace";
            case JUSTDIAL -> "JustDial Portal";
            case LINKEDIN_LEADS -> "LinkedIn Lead Gen";
            case GOOGLE_ADS -> "Google Ads";
            case CUSTOM_WEBHOOK -> "Website / Webhook";
            case ZAPIER -> "Zapier";
            case MAKE -> "Make (Integromat)";
            case OTHER -> "Direct Inbound";
        };
    }

    private Specification<CrmLead> buildSpecification(UUID companyId, LeadFilterRequest filter) {
        return (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            predicates.add(cb.isFalse(root.get("isDeleted")));

            if (filter != null) {
                if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                    String pattern = "%" + filter.getSearch().trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("displayName")), pattern),
                            cb.like(cb.lower(root.get("organizationName")), pattern),
                            cb.like(cb.lower(root.get("leadCode")), pattern),
                            cb.like(cb.lower(root.get("phone")), pattern),
                            cb.like(cb.lower(root.get("email")), pattern)));
                }
                if (filter.getStatusId() != null) {
                    predicates.add(cb.equal(root.get("leadStatusId"), filter.getStatusId()));
                }
                if (filter.getStage() != null) {
                    predicates.add(cb.equal(root.get("leadStage"), filter.getStage()));
                }
                if (filter.getRating() != null) {
                    predicates.add(cb.equal(root.get("scoreGrade"), filter.getRating()));
                }
                if (filter.getOwnerId() != null) {
                    predicates.add(cb.equal(root.get("ownerUserId"), filter.getOwnerId()));
                }
                if (filter.getSourceId() != null) {
                    predicates.add(cb.equal(root.get("leadSourceId"), filter.getSourceId()));
                }
                if (filter.getScoreMin() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("leadScore"), filter.getScoreMin()));
                }
                if (filter.getScoreMax() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("leadScore"), filter.getScoreMax()));
                }
                if (filter.getIsConverted() != null) {
                    predicates.add(cb.equal(root.get("isConverted"), filter.getIsConverted()));
                }
                if (filter.getFromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getFromDate()));
                }
                if (filter.getToDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getToDate()));
                }
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private void sanitizeLead(CrmLead lead) {
        if (lead == null) {
            return;
        }
        lead.setLeadCode(truncate(lead.getLeadCode(), 50));
        lead.setSalutation(truncate(lead.getSalutation(), 20));
        if (lead.getFirstName() == null || lead.getFirstName().isBlank()) {
            lead.setFirstName("Lead");
        } else {
            lead.setFirstName(truncate(lead.getFirstName(), 100));
        }
        lead.setLastName(truncate(lead.getLastName(), 100));
        if (lead.getDisplayName() == null || lead.getDisplayName().isBlank()) {
            lead.setDisplayName(lead.getFirstName());
        }
        lead.setDisplayName(truncate(lead.getDisplayName(), 200));
        lead.setEmail(truncate(lead.getEmail(), 255));
        lead.setNormalizedEmail(truncate(lead.getNormalizedEmail(), 255));
        lead.setPhone(truncate(lead.getPhone(), 30));
        lead.setNormalizedPhone(truncate(lead.getNormalizedPhone(), 20));
        lead.setAlternatePhone(truncate(lead.getAlternatePhone(), 30));
        lead.setWebsite(truncate(lead.getWebsite(), 255));
        lead.setOrganizationName(truncate(lead.getOrganizationName(), 255));
        lead.setDesignation(truncate(lead.getDesignation(), 100));
        lead.setIndustry(truncate(lead.getIndustry(), 100));
        lead.setCompanySize(truncate(lead.getCompanySize(), 50));
        lead.setGstin(truncate(lead.getGstin(), 15));
        lead.setPan(truncate(lead.getPan(), 10));
        lead.setAddressLine1(truncate(lead.getAddressLine1(), 255));
        lead.setAddressLine2(truncate(lead.getAddressLine2(), 255));
        lead.setCity(truncate(lead.getCity(), 100));
        lead.setState(truncate(lead.getState(), 100));
        lead.setStateCode(truncate(lead.getStateCode(), 10));
        lead.setPostalCode(truncate(lead.getPostalCode(), 20));
        lead.setCountry(truncate(lead.getCountry(), 100));
        lead.setExternalLeadId(truncate(lead.getExternalLeadId(), 255));
        lead.setExternalLeadUrl(truncate(lead.getExternalLeadUrl(), 500));
        lead.setUtmSource(truncate(lead.getUtmSource(), 100));
        lead.setUtmMedium(truncate(lead.getUtmMedium(), 100));
        lead.setUtmCampaign(truncate(lead.getUtmCampaign(), 100));
        lead.setUtmContent(truncate(lead.getUtmContent(), 100));
        lead.setUtmTerm(truncate(lead.getUtmTerm(), 100));
        lead.setDedupFingerprint(truncate(lead.getDedupFingerprint(), 64));
        lead.setConsentSource(truncate(lead.getConsentSource(), 100));
    }

    private String truncate(String str, int maxLen) {
        if (str == null) {
            return null;
        }
        String trimmed = str.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
