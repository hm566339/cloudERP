package com.erp.auth_service.service;

import com.erp.auth_service.model.CompanySubscription;
import com.erp.auth_service.model.Subscription;
import com.erp.auth_service.repository.CompanySubscriptionRepository;
import com.erp.auth_service.repository.SubscriptionRepository;
import com.erp.auth_service.utility.CompanySubscriptionStatus;
import com.erp.auth_service.utility.SubscriptionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Periodically transitions expired TRIALING and ACTIVE subscriptions to EXPIRED.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExpirationScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final CompanySubscriptionRepository companySubscriptionRepository;

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void expireElapsedSubscriptions() {
        LocalDateTime now = LocalDateTime.now();
        int expiredOrgSubs = 0;
        int expiredCompSubs = 0;

        List<Subscription> allSubs = subscriptionRepository.findAll();
        for (Subscription sub : allSubs) {
            if (sub.getStatus() == SubscriptionStatus.TRIALING
                    && sub.getTrialEndsAt() != null
                    && sub.getTrialEndsAt().isBefore(now)) {
                sub.setStatus(SubscriptionStatus.EXPIRED);
                subscriptionRepository.save(sub);
                expiredOrgSubs++;
            } else if (sub.getStatus() == SubscriptionStatus.ACTIVE
                    && sub.getCurrentPeriodEnd() != null
                    && sub.getCurrentPeriodEnd().isBefore(now)) {
                sub.setStatus(SubscriptionStatus.EXPIRED);
                subscriptionRepository.save(sub);
                expiredOrgSubs++;
            }
        }

        List<CompanySubscription> allCompSubs = companySubscriptionRepository.findAll();
        for (CompanySubscription compSub : allCompSubs) {
            if ((compSub.getStatus() == CompanySubscriptionStatus.TRIALING
                    || compSub.getStatus() == CompanySubscriptionStatus.ACTIVE)
                    && compSub.getEndAt() != null
                    && compSub.getEndAt().isBefore(now)) {
                compSub.setStatus(CompanySubscriptionStatus.EXPIRED);
                companySubscriptionRepository.save(compSub);
                expiredCompSubs++;
            }
        }

        if (expiredOrgSubs > 0 || expiredCompSubs > 0) {
            log.info("Expired {} organization subscription(s) and {} company subscription(s)",
                    expiredOrgSubs, expiredCompSubs);
        }
    }
}
