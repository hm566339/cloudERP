package com.erp.crm.modules.integration;

import com.erp.crm.modules.integration.controller.CrmIntegrationController;
import com.erp.crm.modules.integration.dto.WebhookAckResponse;
import com.erp.crm.modules.integration.entity.CrmIntegrationChannel;
import com.erp.crm.modules.integration.entity.CrmIntegrationWebhookLog;
import com.erp.crm.modules.integration.entity.TenantIntegrationEntity;
import com.erp.crm.modules.integration.enums.IntegrationProvider;
import com.erp.crm.modules.integration.enums.IntegrationProviderCode;
import com.erp.crm.modules.integration.enums.TenantIntegrationStatus;
import com.erp.crm.modules.integration.enums.WebhookProcessingStatus;
import com.erp.crm.modules.integration.repository.CrmIntegrationChannelRepository;
import com.erp.crm.modules.integration.repository.CrmIntegrationWebhookLogRepository;
import com.erp.crm.modules.integration.repository.CrmTenantIntegrationRepository;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import com.erp.crm.modules.integration.service.TwoTierIntegrationService;
import com.erp.crm.modules.integration.service.serviceImpl.CrmIntegrationServiceImpl;
import com.erp.crm.modules.lead.dto.request.LeadCreateRequest;
import com.erp.crm.modules.lead.dto.response.LeadResponse;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import com.erp.crm.modules.lead.service.CrmLeadService;
import com.erp.crm.modules.setting.entity.CrmLeadSource;
import com.erp.crm.modules.setting.repository.CrmLeadSourceRepository;
import com.erp.crm.modules.workflow.client.CrmWorkflowClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TradeIndiaWebhookIngestionTest {

    @Mock private CrmTenantIntegrationRepository tenantIntegrationRepository;
    @Mock private TenantIntegrationEntityRepository tenantIntegrationEntityRepository;
    @Mock private CrmIntegrationChannelRepository channelRepository;
    @Mock private CrmIntegrationWebhookLogRepository webhookLogRepository;
    @Mock private CrmLeadRepository leadRepository;
    @Mock private CrmLeadSourceRepository leadSourceRepository;
    @Mock private CrmLeadService leadService;
    @Mock private CrmWorkflowClient workflowClient;
    @Mock private TwoTierIntegrationService twoTierIntegrationService;

    private CrmIntegrationServiceImpl integrationService;
    private CrmIntegrationController controller;

    private final UUID companyId = UUID.randomUUID();
    private final UUID integrationId = UUID.randomUUID();
    private final UUID poolId = UUID.fromString("19a52d8c-e53a-4588-9377-93d326ae4f69");
    private final UUID sourceId = UUID.randomUUID();
    private final String slug = "tradeindia-marketplace-lead-inge-186847";

    @BeforeEach
    void setUp() {
        integrationService = new CrmIntegrationServiceImpl(
                tenantIntegrationRepository,
                tenantIntegrationEntityRepository,
                leadRepository,
                webhookLogRepository,
                channelRepository,
                leadSourceRepository,
                leadService,
                new ObjectMapper()
        );
        ReflectionTestUtils.setField(integrationService, "workflowClient", workflowClient);
        controller = new CrmIntegrationController(integrationService, twoTierIntegrationService);

        TenantIntegrationEntity twoTier = TenantIntegrationEntity.builder()
                .id(integrationId)
                .tenantId(companyId)
                .providerCode(IntegrationProviderCode.TRADEINDIA)
                .integrationName("TradeIndia Marketplace Lead Ingestion")
                .status(TenantIntegrationStatus.CONNECTED)
                .webhookSlug(slug)
                .credentialsJson("{\"userid\":\"10861372\",\"profile_id\":\"17962325\"}")
                .routingConfigJson("{\"autoQualify\":true,\"poolId\":\"" + poolId + "\"}")
                .isDeleted(false)
                .build();

        CrmIntegrationChannel channel = CrmIntegrationChannel.builder()
                .id(UUID.randomUUID())
                .providerCode(IntegrationProvider.TRADEINDIA)
                .providerName("TradeIndia Marketplace")
                .build();

        CrmLeadSource tradeIndiaSource = CrmLeadSource.builder()
                .id(sourceId)
                .sourceCode("TRADEINDIA")
                .sourceName("TradeIndia")
                .build();

        when(tenantIntegrationRepository.findByWebhookSlugAndIsDeletedFalse(slug)).thenReturn(Optional.empty());
        when(tenantIntegrationEntityRepository.findByWebhookSlugAndIsDeletedFalse(slug)).thenReturn(Optional.of(twoTier));
        when(channelRepository.findByProviderCode(IntegrationProvider.TRADEINDIA)).thenReturn(Optional.of(channel));
        when(channelRepository.findById(channel.getId())).thenReturn(Optional.of(channel));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(companyId, "TRADEINDIA"))
                .thenReturn(Optional.of(tradeIndiaSource));
        when(webhookLogRepository.existsByCompanyIdAndIdempotencyHash(eq(companyId), any())).thenReturn(false);
        when(webhookLogRepository.save(any(CrmIntegrationWebhookLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(leadRepository.existsByCompanyIdAndExternalLeadIdAndIsDeletedFalse(eq(companyId), any())).thenReturn(false);
        when(leadService.createLead(any(LeadCreateRequest.class), eq(companyId)))
                .thenReturn(LeadResponse.builder()
                        .id(UUID.randomUUID())
                        .leadCode("LD-2026-99001")
                        .tenantIntegrationId(integrationId)
                        .integrationProviderCode("TRADEINDIA")
                        .externalLeadId("TI-RFI-987654")
                        .build());
    }

    @Test
    void ingestsTradeIndiaJsonWebhookWithPoolAndAutoQualify() {
        String payload = """
                {
                  "rfi_id": "TI-RFI-987654",
                  "sender_name": "Rajesh Kumar",
                  "sender_mobile": "+919876543210",
                  "sender_email": "rajesh@kumarsteel.in",
                  "sender_co": "Kumar Steel Works",
                  "sender_city": "Pune",
                  "sender_state": "Maharashtra",
                  "product_name": "Industrial Hydraulic Valve",
                  "message": "Need quote for 50 units"
                }
                """;

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/crm/integrations/webhook/" + slug);
        req.setContentType("application/json");
        req.setRemoteAddr("103.21.58.10");

        ResponseEntity<WebhookAckResponse> response = controller.handleWebhook(slug, payload, req);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProcessingStatus()).isEqualTo("PROCESSED");

        ArgumentCaptor<LeadCreateRequest> captor = ArgumentCaptor.forClass(LeadCreateRequest.class);
        verify(leadService).createLead(captor.capture(), eq(companyId));

        LeadCreateRequest captured = captor.getValue();
        assertThat(captured.getFirstName()).isEqualTo("Rajesh");
        assertThat(captured.getLastName()).isEqualTo("Kumar");
        assertThat(captured.getOrganizationName()).isEqualTo("Kumar Steel Works");
        assertThat(captured.getExternalLeadId()).isEqualTo("TI-RFI-987654");
        assertThat(captured.getTenantIntegrationId()).isEqualTo(integrationId);
        assertThat(captured.getLeadSourceId()).isEqualTo(sourceId);
        assertThat(captured.getRoutingPoolId()).isEqualTo(poolId);
        assertThat(captured.getAutoQualify()).isTrue();

        ArgumentCaptor<CrmIntegrationWebhookLog> logCaptor = ArgumentCaptor.forClass(CrmIntegrationWebhookLog.class);
        verify(webhookLogRepository, atLeast(2)).save(logCaptor.capture());
        assertThat(logCaptor.getAllValues().get(logCaptor.getAllValues().size() - 1).getProcessingStatus())
                .isEqualTo(WebhookProcessingStatus.PROCESSED);
    }

    @Test
    void ingestsTradeIndiaGetQueryParamWebhook() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/crm/integrations/webhook/" + slug);
        req.setParameter("rfi_id", "TI-GET-112233");
        req.setParameter("sender_name", "Meena Patel");
        req.setParameter("sender_mobile", "9820012345");
        req.setParameter("sender_co", "Patel Packaging");
        req.setParameter("product_name", "Corrugated Boxes");

        ResponseEntity<?> response = controller.verifyWebhook(slug, null, null, null, null, null, null, req);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isInstanceOf(WebhookAckResponse.class);

        ArgumentCaptor<LeadCreateRequest> captor = ArgumentCaptor.forClass(LeadCreateRequest.class);
        verify(leadService).createLead(captor.capture(), eq(companyId));
        assertThat(captor.getValue().getExternalLeadId()).isEqualTo("TI-GET-112233");
        assertThat(captor.getValue().getFirstName()).isEqualTo("Meena");
        assertThat(captor.getValue().getTenantIntegrationId()).isEqualTo(integrationId);
    }

    @Test
    void ingestsTradeIndiaFormUrlEncodedWebhook() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/crm/integrations/webhook/" + slug);
        req.setContentType("application/x-www-form-urlencoded");
        req.setParameter("rfi_id", "TI-FORM-445566");
        req.setParameter("sender_name", "Vikram Joshi");
        req.setParameter("sender_email", "vikram@joshiengg.com");

        ResponseEntity<WebhookAckResponse> response = controller.handleWebhook(slug, null, req);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        ArgumentCaptor<LeadCreateRequest> captor = ArgumentCaptor.forClass(LeadCreateRequest.class);
        verify(leadService).createLead(captor.capture(), eq(companyId));
        assertThat(captor.getValue().getExternalLeadId()).isEqualTo("TI-FORM-445566");
        assertThat(captor.getValue().getEmail()).isEqualTo("vikram@joshiengg.com");
    }
}
