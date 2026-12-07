package com.erp.crm.modules.integration.service.serviceImpl;

import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.integration.entity.CrmIntegrationChannel;
import com.erp.crm.modules.integration.entity.CrmIntegrationWebhookLog;
import com.erp.crm.modules.integration.entity.CrmTenantIntegration;
import com.erp.crm.modules.integration.enums.IntegrationProvider;
import com.erp.crm.modules.integration.repository.CrmIntegrationChannelRepository;
import com.erp.crm.modules.integration.repository.CrmIntegrationWebhookLogRepository;
import com.erp.crm.modules.integration.repository.CrmTenantIntegrationRepository;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import com.erp.crm.modules.lead.service.CrmLeadService;
import com.erp.crm.modules.setting.entity.CrmLeadSource;
import com.erp.crm.modules.setting.repository.CrmLeadSourceRepository;
import com.erp.crm.modules.workflow.client.CrmWorkflowClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmIntegrationEventsTest {

    @Mock private CrmTenantIntegrationRepository tenantIntegrationRepository;
    @Mock private TenantIntegrationEntityRepository tenantIntegrationEntityRepository;
    @Mock private CrmLeadRepository leadRepository;
    @Mock private CrmIntegrationWebhookLogRepository webhookLogRepository;
    @Mock private CrmIntegrationChannelRepository channelRepository;
    @Mock private CrmLeadSourceRepository leadSourceRepository;
    @Mock private CrmLeadService leadService;
    @Mock private CrmWorkflowClient workflowClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void webhookFailureEmitsCrmIntegrationSyncFailedScopedByCompanyId() {
        UUID companyId = UUID.randomUUID();
        UUID integrationId = UUID.randomUUID();
        UUID channelId = UUID.randomUUID();

        CrmIntegrationChannel channel = CrmIntegrationChannel.builder()
                .id(channelId)
                .providerCode(IntegrationProvider.INDIAMART)
                .build();

        CrmTenantIntegration integration = CrmTenantIntegration.builder()
                .id(integrationId)
                .integrationChannelId(channelId)
                .connectionName("IndiaMART Webhook")
                .webhookSlug("im-test-slug")
                .build();
        integration.setCompanyId(companyId);

        when(tenantIntegrationRepository.findByWebhookSlugAndIsDeletedFalse("im-test-slug"))
                .thenReturn(Optional.of(integration));
        when(webhookLogRepository.existsByCompanyIdAndIdempotencyHash(eq(companyId), anyString()))
                .thenReturn(false);
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));
        when(webhookLogRepository.save(any(CrmIntegrationWebhookLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(companyId, "INDIAMART"))
                .thenReturn(Optional.of(CrmLeadSource.builder().id(UUID.randomUUID()).sourceCode("INDIAMART").sourceName("IndiaMART").build()));
        when(leadService.createLead(any(), eq(companyId)))
                .thenThrow(new RuntimeException("Simulated downstream lead ingestion failure"));

        CrmIntegrationServiceImpl service = new CrmIntegrationServiceImpl(
                tenantIntegrationRepository,
                tenantIntegrationEntityRepository,
                leadRepository,
                webhookLogRepository,
                channelRepository,
                leadSourceRepository,
                leadService,
                objectMapper
        );
        ReflectionTestUtils.setField(service, "workflowClient", workflowClient);

        CurrentUserContext.setCompanyId(companyId);
        try {
            service.handleWebhook("im-test-slug", "{\"name\":\"Ravi\",\"phone\":\"9876543210\"}", "127.0.0.1", Map.of());

            ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
            verify(workflowClient).publishDomainEvent(
                    eq(companyId),
                    eq("CRM_INTEGRATION_SYNC_FAILED"),
                    eq("INTEGRATION"),
                    eq(integrationId.toString()),
                    eq("IndiaMART Webhook"),
                    payloadCaptor.capture()
            );
            Map<String, Object> captured = payloadCaptor.getValue();
            assertEquals(companyId.toString(), captured.get("companyId"));
            assertEquals("INDIAMART", captured.get("channelType"));
            assertEquals("IndiaMART Webhook", captured.get("channelName"));
            assertTrue(String.valueOf(captured.get("errorMessage")).contains("Simulated downstream lead ingestion failure"));
        } finally {
            CurrentUserContext.clear();
        }
    }
}
