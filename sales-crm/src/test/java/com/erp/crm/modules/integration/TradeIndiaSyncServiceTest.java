package com.erp.crm.modules.integration;

import com.erp.crm.common.exception.BusinessValidationException;
import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.integration.dto.ConnectionTestRequest;
import com.erp.crm.modules.integration.dto.ConnectionTestResponse;
import com.erp.crm.modules.integration.dto.SyncTriggerResponse;
import com.erp.crm.modules.integration.entity.CrmIntegrationWebhookLog;
import com.erp.crm.modules.integration.entity.IntegrationProviderEntity;
import com.erp.crm.modules.integration.entity.TenantIntegrationEntity;
import com.erp.crm.modules.integration.enums.IntegrationProvider;
import com.erp.crm.modules.integration.enums.IntegrationProviderCode;
import com.erp.crm.modules.integration.enums.TenantIntegrationStatus;
import com.erp.crm.modules.integration.enums.WebhookProcessingStatus;
import com.erp.crm.modules.integration.repository.CrmIntegrationChannelRepository;
import com.erp.crm.modules.integration.repository.CrmIntegrationWebhookLogRepository;
import com.erp.crm.modules.integration.repository.CrmTenantIntegrationRepository;
import com.erp.crm.modules.integration.repository.IntegrationProviderRepository;
import com.erp.crm.modules.integration.repository.TenantIntegrationEntityRepository;
import com.erp.crm.modules.integration.service.serviceImpl.TwoTierIntegrationServiceImpl;
import com.erp.crm.modules.lead.dto.request.LeadCreateRequest;
import com.erp.crm.modules.lead.dto.response.LeadResponse;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import com.erp.crm.modules.lead.service.CrmLeadService;
import com.erp.crm.modules.setting.entity.CrmLeadSource;
import com.erp.crm.modules.setting.repository.CrmLeadSourceRepository;
import com.erp.crm.modules.workflow.client.CrmWorkflowClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TradeIndiaSyncServiceTest {

    @Mock private IntegrationProviderRepository providerRepository;
    @Mock private TenantIntegrationEntityRepository tenantIntegrationRepository;
    @Mock private CrmIntegrationChannelRepository channelRepository;
    @Mock private CrmTenantIntegrationRepository legacyTenantIntegrationRepository;
    @Mock private CrmLeadRepository leadRepository;
    @Mock private CrmLeadService leadService;
    @Mock private CrmLeadSourceRepository leadSourceRepository;
    @Mock private CrmWorkflowClient workflowClient;
    @Mock private CrmIntegrationWebhookLogRepository webhookLogRepository;

    private TestableTwoTierIntegrationService service;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID integrationId = UUID.randomUUID();
    private final UUID poolId = UUID.fromString("19a52d8c-e53a-4588-9377-93d326ae4f69");
    private final UUID sourceId = UUID.randomUUID();
    private TenantIntegrationEntity tradeIndiaEntity;

    static class TestableTwoTierIntegrationService extends TwoTierIntegrationServiceImpl {
        private java.util.function.Function<String, HttpResponseData> httpHandler;

        TestableTwoTierIntegrationService(
                IntegrationProviderRepository providerRepository,
                TenantIntegrationEntityRepository tenantIntegrationRepository,
                CrmIntegrationChannelRepository channelRepository,
                CrmTenantIntegrationRepository legacyTenantIntegrationRepository,
                CrmLeadRepository leadRepository,
                CrmLeadService leadService,
                CrmLeadSourceRepository leadSourceRepository,
                CrmIntegrationWebhookLogRepository webhookLogRepository,
                ObjectMapper objectMapper) {
            super(providerRepository, tenantIntegrationRepository, channelRepository,
                    legacyTenantIntegrationRepository, leadRepository, leadService,
                    leadSourceRepository, webhookLogRepository, objectMapper);
        }

        void setHttpHandler(java.util.function.Function<String, HttpResponseData> httpHandler) {
            this.httpHandler = httpHandler;
        }

        @Override
        protected HttpResponseData httpGetDetailed(String urlString, int timeoutSeconds) {
            return httpHandler.apply(urlString);
        }

        @Override
        protected String httpGet(String urlString, int timeoutSeconds) {
            HttpResponseData res = httpHandler.apply(urlString);
            return res != null ? res.body() : null;
        }
    }

    @BeforeEach
    void setUp() {
        service = new TestableTwoTierIntegrationService(
                providerRepository,
                tenantIntegrationRepository,
                channelRepository,
                legacyTenantIntegrationRepository,
                leadRepository,
                leadService,
                leadSourceRepository,
                webhookLogRepository,
                new ObjectMapper()
        );
        ReflectionTestUtils.setField(service, "workflowClient", workflowClient);
        ReflectionTestUtils.setField(service, "tradeIndiaMaxRetryAttempts", 3);
        ReflectionTestUtils.setField(service, "tradeIndiaRetryBaseDelayMs", 1L);

        tradeIndiaEntity = TenantIntegrationEntity.builder()
                .id(integrationId)
                .tenantId(tenantId)
                .providerCode(IntegrationProviderCode.TRADEINDIA)
                .integrationName("TradeIndia Marketplace Lead Ingestion")
                .credentialsJson("{\"userid\":\"10861372\",\"profile_id\":\"17962325\",\"key\":\"secret_api_key_123\"}")
                .routingConfigJson("{\"poolId\":\"" + poolId + "\",\"autoQualify\":true}")
                .status(TenantIntegrationStatus.CONNECTED)
                .webhookSlug("tradeindia-marketplace-lead-inge-186847")
                .lastSyncedAt(null)
                .isDeleted(false)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "admin",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_OWNER"), new SimpleGrantedAuthority("CRM_INTEGRATIONS_MANAGE"))
                )
        );
        CurrentUserContext.setCompanyId(tenantId);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clearCompanyId();
        SecurityContextHolder.clearContext();
    }

    @Test
    void triggerSync_http403Maintenance_retriesWithBackoff_preservesFailure_andDoesNotUpdateLastSyncedAt() {
        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(tradeIndiaEntity));
        when(providerRepository.findByCode(IntegrationProviderCode.TRADEINDIA))
                .thenReturn(Optional.of(IntegrationProviderEntity.builder()
                        .code(IntegrationProviderCode.TRADEINDIA)
                        .isEnabled(true)
                        .build()));
        when(webhookLogRepository.save(any(CrmIntegrationWebhookLog.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        int[] attempts = {0};
        service.setHttpHandler(url -> {
            attempts[0]++;
            return new TwoTierIntegrationServiceImpl.HttpResponseData(
                    403,
                    null,
                    "<html><body><h1>403 Forbidden</h1><p>Site under maintenance. Please try again later.</p></body></html>"
            );
        });

        BusinessValidationException ex = assertThrows(BusinessValidationException.class,
                () -> service.triggerSync(integrationId, tenantId));

        assertEquals(3, attempts[0], "Should retry temporary 403 maintenance 3 times with exponential backoff");
        assertTrue(ex.getMessage().contains("HTTP 403"));
        assertTrue(ex.getMessage().contains("Maintenance"));
        assertFalse(ex.getMessage().contains("secret_api_key_123"), "API key must never appear in error messages");

        assertNull(tradeIndiaEntity.getLastSyncedAt(), "lastSyncedAt must NOT be updated on failed sync");
        verify(tenantIntegrationRepository, never()).save(any(TenantIntegrationEntity.class));

        ArgumentCaptor<CrmIntegrationWebhookLog> logCaptor = ArgumentCaptor.forClass(CrmIntegrationWebhookLog.class);
        verify(webhookLogRepository).save(logCaptor.capture());
        CrmIntegrationWebhookLog savedLog = logCaptor.getValue();
        assertEquals(WebhookProcessingStatus.FAILED, savedLog.getProcessingStatus());
        assertNull(savedLog.getTenantIntegrationId(), "Must not violate FK when no legacy row exists");
        assertEquals("TWO_TIER_SYNC:" + integrationId, savedLog.getExternalEventId());
        assertEquals(IntegrationProvider.TRADEINDIA, savedLog.getProviderCode());
        assertEquals(3, savedLog.getRetryCount());
        assertNotNull(savedLog.getNextRetryAt());
        assertTrue(savedLog.getErrorMessage().contains("HTTP 403"));
    }

    @Test
    void triggerSync_recoversAfterTransient403And503_andIngestsLeadWithTenantIntegrationId() {
        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(tradeIndiaEntity));
        when(providerRepository.findByCode(IntegrationProviderCode.TRADEINDIA))
                .thenReturn(Optional.of(IntegrationProviderEntity.builder()
                        .code(IntegrationProviderCode.TRADEINDIA)
                        .isEnabled(true)
                        .build()));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(tenantId, "TRADEINDIA"))
                .thenReturn(Optional.of(CrmLeadSource.builder().id(sourceId).sourceCode("TRADEINDIA").build()));
        when(leadRepository.existsByCompanyIdAndExternalLeadIdAndIsDeletedFalse(tenantId, "TI-RFI-9001"))
                .thenReturn(false);
        when(leadService.createLead(any(LeadCreateRequest.class), eq(tenantId)))
                .thenAnswer(inv -> {
                    LeadCreateRequest req = inv.getArgument(0);
                    return LeadResponse.builder()
                            .id(UUID.randomUUID())
                            .leadCode("LD-2026-99001")
                            .tenantIntegrationId(req.getTenantIntegrationId())
                            .integrationProviderCode("TRADEINDIA")
                            .integrationDisplayName("TradeIndia Marketplace Lead Ingestion")
                            .externalLeadId(req.getExternalLeadId())
                            .build();
                });
        when(tenantIntegrationRepository.save(any(TenantIntegrationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        int[] attempts = {0};
        service.setHttpHandler(url -> {
            attempts[0]++;
            if (attempts[0] == 1) {
                return new TwoTierIntegrationServiceImpl.HttpResponseData(403, null, "Under maintenance");
            }
            if (attempts[0] == 2) {
                return new TwoTierIntegrationServiceImpl.HttpResponseData(503, null, "Service Unavailable");
            }
            String json = """
                    [
                      {
                        "rfi_id": "TI-RFI-9001",
                        "sender_name": "Karan Mehta",
                        "sender_mobile": "+919876543210",
                        "sender_email": "karan@mehtasteels.com",
                        "sender_co": "Mehta Steels Pvt Ltd",
                        "sender_city": "Pune",
                        "sender_state": "Maharashtra",
                        "product_name": "CNC Hydraulic Press",
                        "message": "Need quote for 5 units"
                      }
                    ]
                    """;
            return new TwoTierIntegrationServiceImpl.HttpResponseData(200, json, null);
        });

        SyncTriggerResponse response = service.triggerSync(integrationId, tenantId);

        assertEquals(3, attempts[0]);
        assertEquals("TRIGGERED", response.getSyncStatus());
        assertEquals(1, response.getQueuedRecords());
        assertNotNull(tradeIndiaEntity.getLastSyncedAt());

        ArgumentCaptor<LeadCreateRequest> leadCaptor = ArgumentCaptor.forClass(LeadCreateRequest.class);
        verify(leadService).createLead(leadCaptor.capture(), eq(tenantId));
        LeadCreateRequest createdReq = leadCaptor.getValue();
        assertEquals(integrationId, createdReq.getTenantIntegrationId());
        assertEquals("TI-RFI-9001", createdReq.getExternalLeadId());
        assertEquals(poolId, createdReq.getRoutingPoolId());
        assertEquals(Boolean.TRUE, createdReq.getAutoQualify());
        assertEquals("Karan", createdReq.getFirstName());
        assertEquals("Mehta", createdReq.getLastName());
    }

    @Test
    void testConnection_tradeIndiaHttp403_returnsVerifiedFalse() {
        when(providerRepository.findByCode(IntegrationProviderCode.TRADEINDIA))
                .thenReturn(Optional.of(IntegrationProviderEntity.builder()
                        .code(IntegrationProviderCode.TRADEINDIA)
                        .isEnabled(true)
                        .build()));

        service.setHttpHandler(url -> new TwoTierIntegrationServiceImpl.HttpResponseData(
                403, null, "Maintenance in progress"));

        ConnectionTestRequest req = ConnectionTestRequest.builder()
                .providerCode(IntegrationProviderCode.TRADEINDIA)
                .credentials(Map.of(
                        "userid", "10861372",
                        "profile_id", "17962325",
                        "key", "secret_api_key_123"
                ))
                .build();

        ConnectionTestResponse res = service.testConnection(req);
        assertFalse(res.isSuccess());
        assertFalse(res.isVerified());
        assertTrue(res.getMessage().contains("HTTP 403"));
    }

    @Test
    void triggerSync_defaultWithoutCustomDates_queriesSingleDayWindowWithin24Hours() {
        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(tradeIndiaEntity));
        when(providerRepository.findByCode(IntegrationProviderCode.TRADEINDIA))
                .thenReturn(Optional.of(IntegrationProviderEntity.builder()
                        .code(IntegrationProviderCode.TRADEINDIA)
                        .isEnabled(true)
                        .build()));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(tenantId, "TRADEINDIA"))
                .thenReturn(Optional.of(CrmLeadSource.builder().id(sourceId).sourceCode("TRADEINDIA").build()));
        when(tenantIntegrationRepository.save(any(TenantIntegrationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<String> calledUrls = new java.util.ArrayList<>();
        service.setHttpHandler(url -> {
            calledUrls.add(url);
            return new TwoTierIntegrationServiceImpl.HttpResponseData(200, "[]", null);
        });

        SyncTriggerResponse response = service.triggerSync(integrationId, tenantId);

        assertEquals("TRIGGERED", response.getSyncStatus());
        assertEquals(0, response.getQueuedRecords());
        assertEquals(1, calledUrls.size());
        String todayStr = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        assertTrue(calledUrls.get(0).contains("from_date=" + todayStr));
        assertTrue(calledUrls.get(0).contains("to_date=" + todayStr));
    }

    @Test
    void triggerSync_multiDayRange_chunksInto24HourSingleDayRequests() {
        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(tradeIndiaEntity));
        when(providerRepository.findByCode(IntegrationProviderCode.TRADEINDIA))
                .thenReturn(Optional.of(IntegrationProviderEntity.builder()
                        .code(IntegrationProviderCode.TRADEINDIA)
                        .isEnabled(true)
                        .build()));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(tenantId, "TRADEINDIA"))
                .thenReturn(Optional.of(CrmLeadSource.builder().id(sourceId).sourceCode("TRADEINDIA").build()));
        when(leadRepository.existsByCompanyIdAndExternalLeadIdAndIsDeletedFalse(eq(tenantId), anyString()))
                .thenReturn(false);
        when(leadService.createLead(any(LeadCreateRequest.class), eq(tenantId)))
                .thenAnswer(inv -> LeadResponse.builder().id(UUID.randomUUID()).build());
        when(tenantIntegrationRepository.save(any(TenantIntegrationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        List<String> calledUrls = new java.util.ArrayList<>();
        service.setHttpHandler(url -> {
            calledUrls.add(url);
            String rfi = url.contains("2026-12-14") ? "TI-DAY-1" : "TI-DAY-2";
            String json = "[{\"rfi_id\":\"" + rfi + "\",\"sender_name\":\"Buyer\",\"sender_mobile\":\"9999999999\"}]";
            return new TwoTierIntegrationServiceImpl.HttpResponseData(200, json, null);
        });

        java.time.LocalDate from = java.time.LocalDate.of(2026, 12, 14);
        java.time.LocalDate to = java.time.LocalDate.of(2026, 12, 15);
        SyncTriggerResponse response = service.triggerSync(integrationId, tenantId, from, to, null);

        assertEquals(2, calledUrls.size());
        assertTrue(calledUrls.get(0).contains("from_date=2026-12-14&to_date=2026-12-14"));
        assertTrue(calledUrls.get(1).contains("from_date=2026-12-15&to_date=2026-12-15"));
        assertEquals(2, response.getQueuedRecords());
    }

    @Test
    void triggerSync_invertedDateRange_throwsBusinessValidationException() {
        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(tradeIndiaEntity));

        java.time.LocalDate from = java.time.LocalDate.of(2026, 12, 16);
        java.time.LocalDate to = java.time.LocalDate.of(2026, 12, 14);

        assertThrows(com.erp.crm.common.exception.BusinessValidationException.class,
                () -> service.triggerSync(integrationId, tenantId, from, to, null));
    }

    @Test
    void triggerSync_indiaMart_propagatesRoutingPoolIdFromRoutingConfig() {
        UUID poolId = UUID.randomUUID();
        TenantIntegrationEntity indiaMartEntity = TenantIntegrationEntity.builder()
                .id(integrationId)
                .tenantId(tenantId)
                .providerCode(IntegrationProviderCode.INDIAMART)
                .status(TenantIntegrationStatus.CONNECTED)
                .credentialsJson("{\"crmKey\":\"live_im_key_123\"}")
                .routingConfigJson("{\"poolId\":\"" + poolId + "\",\"autoQualify\":true}")
                .build();

        when(tenantIntegrationRepository.findByIdAndTenantIdAndIsDeletedFalse(integrationId, tenantId))
                .thenReturn(Optional.of(indiaMartEntity));
        when(leadSourceRepository.findByCompanyIdAndSourceCodeAndIsDeletedFalse(tenantId, "INDIAMART"))
                .thenReturn(Optional.of(CrmLeadSource.builder().id(UUID.randomUUID()).sourceCode("INDIAMART").build()));
        when(leadRepository.existsByCompanyIdAndExternalLeadIdAndIsDeletedFalse(tenantId, "IM-Q-101"))
                .thenReturn(false);

        service.setHttpHandler(url -> new TwoTierIntegrationServiceImpl.HttpResponseData(
                200,
                "{\"RESPONSE\":[{\"QUERY_ID\":\"IM-Q-101\",\"SENDER_NAME\":\"Ravi\",\"SENDER_MOBILE\":\"9876543210\"}]}",
                null));

        SyncTriggerResponse response = service.triggerSync(integrationId, tenantId, null, null, null);

        assertEquals(1, response.getQueuedRecords());
        ArgumentCaptor<LeadCreateRequest> reqCaptor = ArgumentCaptor.forClass(LeadCreateRequest.class);
        verify(leadService).createLead(reqCaptor.capture(), eq(tenantId));
        assertEquals(poolId, reqCaptor.getValue().getRoutingPoolId());
        assertEquals(Boolean.TRUE, reqCaptor.getValue().getAutoQualify());
    }
}
