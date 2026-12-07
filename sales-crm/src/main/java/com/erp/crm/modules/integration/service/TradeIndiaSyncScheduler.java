package com.erp.crm.modules.integration.service;

import com.erp.crm.modules.integration.entity.TenantIntegrationEntity;
import com.erp.crm.modules.integration.enums.IntegrationProviderCode;
import com.erp.crm.modules.integration.enums.TenantIntegrationStatus;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Periodically polls TradeIndia Pull API for CONNECTED integrations
 * that have Pull API credentials configured.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TradeIndiaSyncScheduler {

    private final TenantIntegrationEntityRepository tenantIntegrationRepository;
    private final TwoTierIntegrationService twoTierIntegrationService;

    @Scheduled(
            fixedDelayString = "${crm.integrations.tradeindia.poll-interval-ms:300000}",
            initialDelayString = "${crm.integrations.tradeindia.initial-delay-ms:60000}"
    )
    public void pollConnectedTradeIndiaIntegrations() {
        List<TenantIntegrationEntity> integrations = tenantIntegrationRepository
                .findByProviderCodeAndStatusAndIsDeletedFalse(
                        IntegrationProviderCode.TRADEINDIA,
                        TenantIntegrationStatus.CONNECTED);

        if (integrations.isEmpty()) {
            return;
        }

        for (TenantIntegrationEntity integration : integrations) {
            String creds = integration.getCredentialsJson();
            if (creds == null || !creds.contains("userid") || !creds.contains("profile_id") || !creds.contains("\"key\"")) {
                continue;
            }
            try {
                twoTierIntegrationService.triggerSync(integration.getId(), integration.getTenantId());
            } catch (Exception e) {
                log.warn("Scheduled TradeIndia pull sync failed for integration [{}] tenant [{}]: {}",
                        integration.getId(), integration.getTenantId(), e.getMessage());
            }
        }
    }
}
