package com.erp.crm.modules.activity;

import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.activity.dto.request.ActivityRequest;
import com.erp.crm.modules.activity.dto.response.ActivityResponse;
import com.erp.crm.modules.activity.entity.CrmActivity;
import com.erp.crm.modules.activity.repository.CrmActivityRepository;
import com.erp.crm.modules.activity.service.serviceImpl.CrmActivityServiceImpl;
import com.erp.crm.modules.lead.entity.CrmLead;
import com.erp.crm.modules.lead.repository.CrmLeadRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmActivityServiceImplTest {

    @Mock
    private CrmActivityRepository activityRepository;

    @Mock
    private CrmLeadRepository leadRepository;

    private CrmActivityServiceImpl activityService;

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID leadId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        activityService = new CrmActivityServiceImpl(activityRepository);
        ReflectionTestUtils.setField(activityService, "leadRepository", leadRepository);

        CurrentUserContext.setCompanyId(companyId);
        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setUserFullName("Rohit Sharma");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clearCompanyId();
        CurrentUserContext.clearUserId();
        CurrentUserContext.clearUserFullName();
    }

    @Test
    void logCallOnLead_persistsDurationOutcomePerformer_andUpdatesLeadContactTimestamps() {
        CrmLead lead = CrmLead.builder()
                .id(leadId)
                .firstName("Aarav")
                .lastName("Patel")
                .displayName("Aarav Patel")
                .leadCode("LD-2026-00042")
                .build();
        lead.setCompanyId(companyId);

        when(leadRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, leadId))
                .thenReturn(Optional.of(lead));
        when(leadRepository.findAllById(any())).thenReturn(java.util.List.of(lead));
        when(leadRepository.save(any(CrmLead.class))).thenAnswer(inv -> inv.getArgument(0));
        when(activityRepository.save(any(CrmActivity.class))).thenAnswer(inv -> {
            CrmActivity act = inv.getArgument(0);
            act.setId(UUID.randomUUID());
            act.setCreatedAt(LocalDateTime.now());
            return act;
        });

        LocalDateTime nextFollowUp = LocalDateTime.of(2026, 12, 20, 11, 30);
        ActivityRequest req = ActivityRequest.builder()
                .entityType("LEAD")
                .entityId(leadId)
                .activityType("CALL")
                .subject("Discovery call with Aarav Patel")
                .description("Discussed pricing and 500-unit requirement.")
                .outcome("CALLBACK_REQUESTED")
                .durationMinutes(12)
                .nextFollowUpDate(nextFollowUp)
                .build();

        ActivityResponse res = activityService.logActivity(req, companyId);

        assertNotNull(res);
        assertEquals("CALL", res.getActivityType());
        assertEquals(12, res.getDurationMinutes());
        assertEquals("CALLBACK_REQUESTED", res.getCallOutcome());
        assertEquals("CALLBACK_REQUESTED", res.getOutcome());
        assertEquals(userId, res.getPerformedByUserId());
        assertEquals("Rohit Sharma", res.getPerformedByName());
        assertEquals("Rohit Sharma", res.getCreatedByName());
        assertEquals("Aarav Patel", res.getRelatedEntityName());

        ArgumentCaptor<CrmLead> leadCaptor = ArgumentCaptor.forClass(CrmLead.class);
        verify(leadRepository).save(leadCaptor.capture());
        assertNotNull(leadCaptor.getValue().getLastContactedAt());
        assertEquals(nextFollowUp, leadCaptor.getValue().getNextFollowUpDate());
    }
}
