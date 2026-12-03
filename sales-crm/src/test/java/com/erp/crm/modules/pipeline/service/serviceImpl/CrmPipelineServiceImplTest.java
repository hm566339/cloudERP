package com.erp.crm.modules.pipeline.service.serviceImpl;

import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.pipeline.dto.request.PipelineRequest;
import com.erp.crm.modules.pipeline.dto.response.PipelineResponse;
import com.erp.crm.modules.pipeline.entity.CrmPipelineStage;
import com.erp.crm.modules.pipeline.entity.CrmSalesPipeline;
import com.erp.crm.modules.pipeline.enums.PipelineStageCategory;
import com.erp.crm.modules.pipeline.repository.CrmPipelineStageRepository;
import com.erp.crm.modules.pipeline.repository.CrmSalesPipelineRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmPipelineServiceImplTest {

    @Mock
    private CrmSalesPipelineRepository pipelineRepository;
    @Mock
    private CrmPipelineStageRepository stageRepository;

    @InjectMocks
    private CrmPipelineServiceImpl pipelineService;

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void updatePipeline_updatesMetadataRetainsExistingStageAddsNewAndSoftDeletesRemoved() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID pipelineId = UUID.randomUUID();
        UUID stageKeepId = UUID.randomUUID();
        UUID stageRemoveId = UUID.randomUUID();

        CrmSalesPipeline pipeline = CrmSalesPipeline.builder()
                .pipelineCode("PL-2026-0001")
                .pipelineName("Old Pipeline")
                .isDefault(false)
                .isActive(true)
                .build();
        pipeline.setId(pipelineId);
        pipeline.setCompanyId(companyId);

        CrmPipelineStage keptStage = CrmPipelineStage.builder()
                .pipelineId(pipelineId)
                .stageCode("QUALIFICATION")
                .stageName("Qualification")
                .stageOrder(1)
                .stageCategory(PipelineStageCategory.PROSPECTING)
                .winProbabilityPct(10)
                .isActive(true)
                .build();
        keptStage.setId(stageKeepId);
        keptStage.setCompanyId(companyId);

        CrmPipelineStage removedStage = CrmPipelineStage.builder()
                .pipelineId(pipelineId)
                .stageCode("OLD_STAGE")
                .stageName("Old Stage")
                .stageOrder(2)
                .stageCategory(PipelineStageCategory.QUALIFICATION)
                .winProbabilityPct(25)
                .isActive(true)
                .build();
        removedStage.setId(stageRemoveId);
        removedStage.setCompanyId(companyId);

        when(pipelineRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, pipelineId))
                .thenReturn(Optional.of(pipeline));
        when(pipelineRepository.save(any(CrmSalesPipeline.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stageRepository.findByPipelineIdAndIsDeletedFalseOrderByStageOrderAsc(pipelineId))
                .thenReturn(List.of(keptStage, removedStage))
                .thenReturn(List.of(keptStage));
        when(stageRepository.save(any(CrmPipelineStage.class))).thenAnswer(inv -> inv.getArgument(0));

        PipelineRequest request = PipelineRequest.builder()
                .pipelineName("Enterprise B2B Pipeline")
                .pipelineCode("ENT_B2B")
                .isDefault(false)
                .stages(List.of(
                        PipelineRequest.StageRequest.builder()
                                .id(stageKeepId)
                                .stageName("Discovery & Qualification")
                                .stageCategory(PipelineStageCategory.PROSPECTING)
                                .winProbabilityPct(15)
                                .stageOrder(1)
                                .build(),
                        PipelineRequest.StageRequest.builder()
                                .stageName("Closed Won")
                                .stageCategory(PipelineStageCategory.WON)
                                .winProbabilityPct(100)
                                .stageOrder(2)
                                .build()
                ))
                .build();

        PipelineResponse response = pipelineService.updatePipeline(pipelineId, request, companyId);

        assertEquals("Enterprise B2B Pipeline", response.getPipelineName());
        assertEquals("ENT_B2B", response.getPipelineCode());
        assertEquals("Discovery & Qualification", keptStage.getStageName());
        assertEquals(15, keptStage.getWinProbabilityPct());
        assertTrue(Boolean.TRUE.equals(removedStage.getIsDeleted()));
        assertFalse(Boolean.TRUE.equals(removedStage.getIsActive()));
        verify(stageRepository, times(3)).save(any(CrmPipelineStage.class));
    }

    @Test
    void updatePipeline_rejectsFewerThanTwoStages() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID pipelineId = UUID.randomUUID();

        CrmSalesPipeline pipeline = CrmSalesPipeline.builder()
                .pipelineCode("PL-2026-0001")
                .pipelineName("Standard")
                .isDefault(true)
                .build();
        pipeline.setId(pipelineId);
        pipeline.setCompanyId(companyId);

        when(pipelineRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, pipelineId))
                .thenReturn(Optional.of(pipeline));
        when(pipelineRepository.save(any(CrmSalesPipeline.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pipelineRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId))
                .thenReturn(List.of(pipeline));

        PipelineRequest request = PipelineRequest.builder()
                .pipelineName("Standard")
                .isDefault(true)
                .stages(List.of(
                        PipelineRequest.StageRequest.builder()
                                .stageName("Only Stage")
                                .winProbabilityPct(50)
                                .build()
                ))
                .build();

        assertThrows(IllegalArgumentException.class,
                () -> pipelineService.updatePipeline(pipelineId, request, companyId));
    }
}
