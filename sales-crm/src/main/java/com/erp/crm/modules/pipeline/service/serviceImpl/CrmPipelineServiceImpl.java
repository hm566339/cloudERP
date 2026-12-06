package com.erp.crm.modules.pipeline.service.serviceImpl;

import com.erp.crm.common.exception.ResourceNotFoundException;
import com.erp.crm.common.util.TenantUtils;
import com.erp.crm.modules.pipeline.dto.request.PipelineRequest;
import com.erp.crm.modules.pipeline.dto.response.PipelineResponse;
import com.erp.crm.modules.pipeline.entity.CrmPipelineStage;
import com.erp.crm.modules.pipeline.entity.CrmSalesPipeline;
import com.erp.crm.modules.pipeline.enums.PipelineStageCategory;
import com.erp.crm.modules.pipeline.repository.CrmPipelineStageRepository;
import com.erp.crm.modules.pipeline.repository.CrmSalesPipelineRepository;
import com.erp.crm.modules.pipeline.service.CrmPipelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CrmPipelineServiceImpl implements CrmPipelineService {

    private final CrmSalesPipelineRepository pipelineRepository;
    private final CrmPipelineStageRepository stageRepository;

    @Override
    public PipelineResponse createPipeline(PipelineRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        log.info("Creating Sales Pipeline: {} for companyId: {}", request.getPipelineName(), companyId);

        String resolvedCode = (request.getPipelineCode() != null && !request.getPipelineCode().isBlank())
                ? request.getPipelineCode().trim().toUpperCase()
                : generatePipelineCode();

        boolean makeDefault = Boolean.TRUE.equals(request.getIsDefault());
        CrmSalesPipeline pipeline = CrmSalesPipeline.builder()
                .pipelineCode(resolvedCode)
                .pipelineName(request.getPipelineName())
                .description(request.getDescription())
                .isDefault(makeDefault)
                .isActive(true)
                .displayOrder(0)
                .build();
        pipeline.setCompanyId(companyId);
        CrmSalesPipeline savedPipeline = pipelineRepository.save(pipeline);

        if (makeDefault) {
            clearDefaultFlagForOtherPipelines(companyId, savedPipeline.getId());
        }

        if (request.getStages() != null) {
            int order = 1;
            for (PipelineRequest.StageRequest stageReq : request.getStages()) {
                CrmPipelineStage stage = buildNewStage(savedPipeline.getId(), companyId, stageReq, order);
                stageRepository.save(stage);
                order++;
            }
        }

        return getPipelineById(savedPipeline.getId(), companyId);
    }

    @Override
    public PipelineResponse updatePipeline(UUID id, PipelineRequest request, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        log.info("Updating Sales Pipeline: {} for companyId: {}", id, companyId);

        CrmSalesPipeline pipeline = pipelineRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found with id: " + id));

        pipeline.setPipelineName(request.getPipelineName().trim());
        if (request.getPipelineCode() != null && !request.getPipelineCode().isBlank()) {
            pipeline.setPipelineCode(request.getPipelineCode().trim().toUpperCase());
        }
        if (request.getDescription() != null) {
            pipeline.setDescription(request.getDescription());
        }
        boolean makeDefault = Boolean.TRUE.equals(request.getIsDefault());
        pipeline.setIsDefault(makeDefault);
        pipelineRepository.save(pipeline);

        if (makeDefault) {
            clearDefaultFlagForOtherPipelines(companyId, pipeline.getId());
        }

        if (request.getStages() != null) {
            if (request.getStages().size() < 2) {
                throw new IllegalArgumentException("A pipeline requires at least 2 stages.");
            }
            List<CrmPipelineStage> existingStages = stageRepository
                    .findByPipelineIdAndIsDeletedFalseOrderByStageOrderAsc(pipeline.getId());
            java.util.Map<UUID, CrmPipelineStage> existingById = existingStages.stream()
                    .collect(java.util.stream.Collectors.toMap(CrmPipelineStage::getId, s -> s));

            java.util.Set<UUID> retainedIds = new java.util.HashSet<>();
            int order = 1;
            for (PipelineRequest.StageRequest stageReq : request.getStages()) {
                if (stageReq.getId() != null && existingById.containsKey(stageReq.getId())) {
                    CrmPipelineStage existing = existingById.get(stageReq.getId());
                    applyStageUpdates(existing, stageReq, order);
                    stageRepository.save(existing);
                    retainedIds.add(existing.getId());
                } else {
                    CrmPipelineStage created = buildNewStage(pipeline.getId(), companyId, stageReq, order);
                    stageRepository.save(created);
                }
                order++;
            }

            for (CrmPipelineStage oldStage : existingStages) {
                if (!retainedIds.contains(oldStage.getId())) {
                    oldStage.setIsDeleted(true);
                    oldStage.setIsActive(false);
                    stageRepository.save(oldStage);
                }
            }
        }

        return getPipelineById(pipeline.getId(), companyId);
    }

    private void clearDefaultFlagForOtherPipelines(UUID companyId, UUID activeDefaultId) {
        List<CrmSalesPipeline> all = pipelineRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        for (CrmSalesPipeline p : all) {
            if (!p.getId().equals(activeDefaultId) && Boolean.TRUE.equals(p.getIsDefault())) {
                p.setIsDefault(false);
                pipelineRepository.save(p);
            }
        }
    }

    private CrmPipelineStage buildNewStage(UUID pipelineId, UUID companyId, PipelineRequest.StageRequest stageReq, int order) {
        CrmPipelineStage stage = CrmPipelineStage.builder()
                .pipelineId(pipelineId)
                .stageCode(stageReq.getStageCode() != null && !stageReq.getStageCode().isBlank()
                        ? stageReq.getStageCode().trim().toUpperCase()
                        : "STG_" + order)
                .stageName(stageReq.getStageName().trim())
                .stageOrder(stageReq.getStageOrder() != null ? stageReq.getStageOrder() : order)
                .stageCategory(stageReq.getStageCategory() != null ? stageReq.getStageCategory() : PipelineStageCategory.PROSPECTING)
                .winProbabilityPct(stageReq.getWinProbabilityPct() != null ? stageReq.getWinProbabilityPct() : (order * 15))
                .rottingDays(stageReq.getRottingDays() != null ? stageReq.getRottingDays() : 14)
                .slaDays(stageReq.getSlaDays() != null ? stageReq.getSlaDays() : 7)
                .colorCode(stageReq.getColorCode() != null ? stageReq.getColorCode() : "#6366F1")
                .isActive(true)
                .build();
        stage.setCompanyId(companyId);
        return stage;
    }

    private void applyStageUpdates(CrmPipelineStage stage, PipelineRequest.StageRequest stageReq, int order) {
        stage.setStageName(stageReq.getStageName().trim());
        if (stageReq.getStageCode() != null && !stageReq.getStageCode().isBlank()) {
            stage.setStageCode(stageReq.getStageCode().trim().toUpperCase());
        }
        stage.setStageOrder(stageReq.getStageOrder() != null ? stageReq.getStageOrder() : order);
        if (stageReq.getStageCategory() != null) {
            stage.setStageCategory(stageReq.getStageCategory());
        }
        if (stageReq.getWinProbabilityPct() != null) {
            stage.setWinProbabilityPct(stageReq.getWinProbabilityPct());
        }
        if (stageReq.getRottingDays() != null) {
            stage.setRottingDays(stageReq.getRottingDays());
        }
        if (stageReq.getSlaDays() != null) {
            stage.setSlaDays(stageReq.getSlaDays());
        }
        if (stageReq.getColorCode() != null) {
            stage.setColorCode(stageReq.getColorCode());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PipelineResponse getPipelineById(UUID id, UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        CrmSalesPipeline pipeline = pipelineRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found with id: " + id));

        List<CrmPipelineStage> stages = stageRepository.findByPipelineIdAndIsDeletedFalseOrderByStageOrderAsc(pipeline.getId());

        List<PipelineResponse.StageResponse> stageResponses = stages.stream().map(s -> PipelineResponse.StageResponse.builder()
                .id(s.getId())
                .stageCode(s.getStageCode())
                .stageName(s.getStageName())
                .stageOrder(s.getStageOrder())
                .stageCategory(s.getStageCategory())
                .winProbabilityPct(s.getWinProbabilityPct())
                .rottingDays(s.getRottingDays())
                .slaDays(s.getSlaDays())
                .colorCode(s.getColorCode())
                .isActive(s.getIsActive())
                .build()).toList();

        return PipelineResponse.builder()
                .id(pipeline.getId())
                .companyId(pipeline.getCompanyId())
                .pipelineCode(pipeline.getPipelineCode())
                .pipelineName(pipeline.getPipelineName())
                .description(pipeline.getDescription())
                .isDefault(pipeline.getIsDefault())
                .isActive(pipeline.getIsActive())
                .displayOrder(pipeline.getDisplayOrder())
                .stages(stageResponses)
                .createdAt(pipeline.getCreatedAt())
                .updatedAt(pipeline.getUpdatedAt())
                .build();
    }

    @Override
    public void ensureDefaultPipelineInitialized(UUID companyId) {
        if (companyId == null) {
            return;
        }
        List<CrmSalesPipeline> list = pipelineRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        if (list.isEmpty()) {
            seedDefaultPipeline(companyId);
        }
    }

    @Override
    public List<PipelineResponse> getAllPipelines(UUID requestCompanyId) {
        UUID companyId = TenantUtils.resolveCompanyId(requestCompanyId);
        List<CrmSalesPipeline> list = pipelineRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        if (list.isEmpty()) {
            seedDefaultPipeline(companyId);
            list = pipelineRepository.findByCompanyIdAndIsDeletedFalseOrderByDisplayOrderAsc(companyId);
        }
        return list.stream().map(p -> getPipelineById(p.getId(), companyId)).toList();
    }

    private void seedDefaultPipeline(UUID companyId) {
        log.info("Auto-seeding standard Sales Pipeline for company [{}]", companyId);
        try {
            CrmSalesPipeline pipeline = CrmSalesPipeline.builder()
                    .pipelineCode(generatePipelineCode())
                    .pipelineName("Standard Sales Pipeline")
                    .description("Default end-to-end sales lifecycle pipeline")
                    .isDefault(true)
                    .isActive(true)
                    .displayOrder(0)
                    .build();
            pipeline.setCompanyId(companyId);
            CrmSalesPipeline savedPipeline = pipelineRepository.save(pipeline);

            List<CrmPipelineStage> defaultStages = List.of(
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("QUALIFICATION").stageName("Qualification").stageOrder(1).stageCategory(PipelineStageCategory.PROSPECTING).winProbabilityPct(10).rottingDays(14).slaDays(7).colorCode("#3B82F6").isActive(true).build(),
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("NEEDS_ANALYSIS").stageName("Needs Analysis").stageOrder(2).stageCategory(PipelineStageCategory.QUALIFICATION).winProbabilityPct(25).rottingDays(14).slaDays(7).colorCode("#F59E0B").isActive(true).build(),
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("PROPOSAL").stageName("Proposal / Quote").stageOrder(3).stageCategory(PipelineStageCategory.PROPOSAL).winProbabilityPct(50).rottingDays(14).slaDays(7).colorCode("#6366F1").isActive(true).build(),
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("NEGOTIATION").stageName("Negotiation").stageOrder(4).stageCategory(PipelineStageCategory.NEGOTIATION).winProbabilityPct(75).rottingDays(14).slaDays(7).colorCode("#8B5CF6").isActive(true).build(),
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("CLOSED_WON").stageName("Closed Won").stageOrder(5).stageCategory(PipelineStageCategory.WON).winProbabilityPct(100).rottingDays(0).slaDays(0).colorCode("#10B981").isActive(true).build(),
                    CrmPipelineStage.builder().pipelineId(savedPipeline.getId()).stageCode("CLOSED_LOST").stageName("Closed Lost").stageOrder(6).stageCategory(PipelineStageCategory.LOST).winProbabilityPct(0).rottingDays(0).slaDays(0).colorCode("#EF4444").isActive(true).build()
            );
            for (CrmPipelineStage s : defaultStages) {
                s.setCompanyId(companyId);
            }
            stageRepository.saveAll(defaultStages);
        } catch (Exception e) {
            log.warn("Could not auto-seed default pipeline: {}", e.getMessage());
        }
    }

    private String generatePipelineCode() {
        return "PL-" + LocalDate.now().getYear() + "-" + String.format("%04d", ThreadLocalRandom.current().nextInt(1, 9999));
    }
}

