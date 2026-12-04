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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicBillingAndQuotaTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;

    @Test
    void resolvePriceForCycle_computesServerSide15PercentAnnualDiscount() {
        SubscriptionPlan basic = SubscriptionPlan.builder()
                .code("BASIC")
                .price(new BigDecimal("999.00"))
                .billingCycle("MONTHLY")
                .annualDiscountPct(new BigDecimal("15.00"))
                .isTrial(false)
                .build();

        assertEquals(new BigDecimal("999.00"), basic.resolvePriceForCycle("MONTHLY"));
        assertEquals(new BigDecimal("10189.80"), basic.resolvePriceForCycle("ANNUAL"));

        SubscriptionPlan pro = SubscriptionPlan.builder()
                .code("PRO")
                .price(new BigDecimal("2999.00"))
                .billingCycle("MONTHLY")
                .annualDiscountPct(new BigDecimal("15.00"))
                .isTrial(false)
                .build();

        assertEquals(new BigDecimal("2999.00"), pro.resolvePriceForCycle("MONTHLY"));
        assertEquals(new BigDecimal("30589.80"), pro.resolvePriceForCycle("ANNUAL"));

        SubscriptionPlan enterprise = SubscriptionPlan.builder()
                .code("ENTERPRISE")
                .price(new BigDecimal("19999.00"))
                .billingCycle("ANNUAL")
                .annualDiscountPct(BigDecimal.ZERO)
                .isTrial(false)
                .build();

        assertEquals(new BigDecimal("19999.00"), enterprise.resolvePriceForCycle("ANNUAL"));
    }

    @Test
    void planQuotaService_enforcesCompanyAndUserLimitsAndFeatureFlags() {
        PlanQuotaService quotaService = new PlanQuotaService(
                subscriptionRepository,
                subscriptionPlanRepository,
                companyRepository,
                userRepository,
                new ObjectMapper());

        UUID orgId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();

        SubscriptionPlan basic = SubscriptionPlan.builder()
                .code("BASIC")
                .name("Basic Plan")
                .maxCompanies(1)
                .maxUsersPerCompany(5)
                .featureFlagsJson("{\"modules\":[\"ACCOUNT\"],\"manufacturing\":false,\"multiWarehouse\":false}")
                .build();

        Subscription activeSub = Subscription.builder()
                .plan(basic)
                .planCode("BASIC")
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(subscriptionRepository.findEffectiveByOrganizationId(orgId)).thenReturn(Optional.of(activeSub));
        when(companyRepository.countByOrganization_IdAndActiveTrue(orgId)).thenReturn(1L);
        when(userRepository.countByCompanyIdAndAccountStatus(companyId, AccountStatus.ACTIVE)).thenReturn(5L);

        assertThrows(ForbiddenException.class, () -> quotaService.assertCanCreateCompany(orgId));
        assertThrows(ForbiddenException.class, () -> quotaService.assertCanAddUserToCompany(orgId, companyId));
        assertTrue(quotaService.hasFeature(orgId, "ACCOUNT"));
        assertFalse(quotaService.hasFeature(orgId, "manufacturing"));
    }
}
