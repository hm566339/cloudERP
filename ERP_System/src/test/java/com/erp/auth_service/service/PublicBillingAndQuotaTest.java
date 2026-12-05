package com.erp.auth_service.service;

import com.erp.auth_service.exception.ForbiddenException;
import com.erp.auth_service.model.Subscription;
import com.erp.auth_service.model.SubscriptionPlan;
import com.erp.auth_service.repository.CompanyRepository;
import com.erp.auth_service.repository.SubscriptionPlanRepository;
import com.erp.auth_service.repository.SubscriptionRepository;
import com.erp.auth_service.repository.UserRepository;
import com.erp.auth_service.utility.SubscriptionStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PublicBillingAndQuotaTest {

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

        SubscriptionRepository subRepo = stub(SubscriptionRepository.class, (m, args) -> {
            if ("findEffectiveByOrganizationId".equals(m)) return Optional.of(activeSub);
            return null;
        });
        SubscriptionPlanRepository planRepo = stub(SubscriptionPlanRepository.class, (m, args) -> Optional.empty());
        CompanyRepository companyRepo = stub(CompanyRepository.class, (m, args) -> {
            if ("countByOrganization_IdAndActiveTrue".equals(m)) return 1L;
            return 0L;
        });
        UserRepository userRepo = stub(UserRepository.class, (m, args) -> {
            if ("countByCompanyIdAndAccountStatus".equals(m)) return 5L;
            return 0L;
        });

        PlanQuotaService quotaService = new PlanQuotaService(
                subRepo, planRepo, companyRepo, userRepo, new ObjectMapper());

        assertThrows(ForbiddenException.class, () -> quotaService.assertCanCreateCompany(orgId));
        assertThrows(ForbiddenException.class, () -> quotaService.assertCanAddUserToCompany(orgId, companyId));
        assertTrue(quotaService.hasFeature(orgId, "ACCOUNT"));
        assertFalse(quotaService.hasFeature(orgId, "manufacturing"));
    }

    @SuppressWarnings("unchecked")
    private <T> T stub(Class<T> iface, java.util.function.BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> handler.apply(method.getName(), args));
    }
}
