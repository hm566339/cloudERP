package com.erp.auth_service.service;

import com.erp.auth_service.exception.ForbiddenException;
import com.erp.auth_service.model.Subscription;
import com.erp.auth_service.model.SubscriptionPlan;
import com.erp.auth_service.repository.CompanyRepository;
import com.erp.auth_service.repository.SubscriptionPlanRepository;
import com.erp.auth_service.repository.SubscriptionRepository;
import com.erp.auth_service.repository.UserRepository;
import com.erp.auth_service.utility.AccountStatus;
import com.erp.auth_service.utility.SubscriptionStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Reusable plan, quota, and feature-entitlement enforcement service.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlanQuotaService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Optional<SubscriptionPlan> resolveActivePlan(UUID organizationId) {
        Optional<Subscription> subOpt = subscriptionRepository.findEffectiveByOrganizationId(organizationId);
        if (subOpt.isEmpty()) {
            return Optional.empty();
        }
        Subscription sub = subOpt.get();
        if (sub.getStatus() == SubscriptionStatus.EXPIRED || sub.getStatus() == SubscriptionStatus.CANCELLED) {
            return Optional.empty();
        }
        if (sub.getPlan() != null) {
            return Optional.of(sub.getPlan());
        }
        if (sub.getPlanCode() != null) {
            return subscriptionPlanRepository.findByCodeIgnoreCaseAndDeletedFalse(sub.getPlanCode());
        }
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public void assertCanCreateCompany(UUID organizationId) {
        SubscriptionPlan plan = resolveActivePlan(organizationId)
                .orElseThrow(() -> new ForbiddenException("Active subscription required to create a company."));
        Integer maxCompanies = plan.getMaxCompanies();
        if (maxCompanies == null || maxCompanies <= 0) {
            return;
        }
        long currentCompanies = companyRepository.countByOrganization_IdAndActiveTrue(organizationId);
        if (currentCompanies >= maxCompanies) {
            throw new ForbiddenException(String.format(
                    "Company limit reached (%d/%d) for your %s plan. Please upgrade to add more companies.",
                    currentCompanies, maxCompanies, plan.getName()));
        }
    }

    @Transactional(readOnly = true)
    public void assertCanAddUserToCompany(UUID organizationId, UUID companyId) {
        SubscriptionPlan plan = resolveActivePlan(organizationId)
                .orElseThrow(() -> new ForbiddenException("Active subscription required to add team users."));
        Integer maxUsers = plan.getMaxUsersPerCompany();
        if (maxUsers == null || maxUsers <= 0) {
            return;
        }
        long currentUsers = userRepository.countByCompanyIdAndAccountStatus(companyId, AccountStatus.ACTIVE);
        if (currentUsers >= maxUsers) {
            throw new ForbiddenException(String.format(
                    "Team user limit reached (%d/%d) for your %s plan. Please upgrade to add more users.",
                    currentUsers, maxUsers, plan.getName()));
        }
    }

    @Transactional(readOnly = true)
    public boolean hasFeature(UUID organizationId, String featureKey) {
        if (featureKey == null || featureKey.isBlank()) {
            return false;
        }
        Optional<SubscriptionPlan> planOpt = resolveActivePlan(organizationId);
        if (planOpt.isEmpty()) {
            return false;
        }
        SubscriptionPlan plan = planOpt.get();
        String json = plan.getFeatureFlagsJson();
        if (json == null || json.isBlank()) {
            return false;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root.has(featureKey)) {
                return root.get(featureKey).asBoolean(false);
            }
            if (root.has("modules") && root.get("modules").isArray()) {
                for (JsonNode mod : root.get("modules")) {
                    if (featureKey.equalsIgnoreCase(mod.asText())) {
                        return true;
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to parse feature_flags_json for plan {}: {}", plan.getCode(), ex.getMessage());
        }
        return false;
    }
}
