package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.dto.request.CreateAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.UpdateAutomationWorkflowDraftRequest;
import com.erp.workflow.automation.dto.response.AutomationValidationResult;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.AutomationWorkflowVersionResponse;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationAuditEventType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.automation.service.AutomationWorkflowService;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationWorkflowServiceImpl implements AutomationWorkflowService {

    private final AutomationWorkflowRepository workflowRepository;
    private final AutomationWorkflowVersionRepository versionRepository;
    private final AutomationAuditService auditService;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private AutomationSecurityService securityService;

    public void setSecurityService(AutomationSecurityService securityService) {
        this.securityService = securityService;
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse createWorkflow(CreateAutomationWorkflowRequest request, UUID companyId,
            UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
            securityService.validateGraphQuotas(request.getDraftGraph());
        }

        if (!StringUtils.hasText(request.getName())) {
            throw new WorkflowValidationException("Workflow name is required");
        }
        if (workflowRepository.existsByCompanyIdAndNameAndIsDeletedFalse(companyId, request.getName().trim())) {
            throw new WorkflowValidationException(
                    "A workflow with name '" + request.getName().trim() + "' already exists in this company.");
        }

        String initialGraph = StringUtils.hasText(request.getDraftGraph()) ? request.getDraftGraph()
                : "{\"nodes\":[],\"edges\":[]}";

        AutomationWorkflow entity = AutomationWorkflow.builder()
                .companyId(companyId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .status(AutomationWorkflowStatus.DRAFT)
                .triggerType(request.getTriggerType() != null ? request.getTriggerType()
                        : com.erp.workflow.automation.enums.AutomationTriggerType.MANUAL)
                .triggerConfig(request.getTriggerConfig())
                .draftGraph(initialGraph)
                .publishedVersion(null)
                .version(0L)
                .build();

        entity.setCreatedBy(userId);
        entity.setCreatedByUsername(username);
        entity.setUpdatedBy(userId);
        entity.setUpdatedByUsername(username);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        entity.setIsDeleted(false);

        AutomationWorkflow saved = workflowRepository.save(entity);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_CREATED,
                userId,
                username,
                "Created automation workflow: " + saved.getName(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationWorkflowResponse getWorkflow(UUID id, UUID companyId) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        AutomationWorkflow workflow = findWorkflow(id, companyId);
        return toWorkflowResponse(workflow);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AutomationWorkflowResponse> listWorkflows(UUID companyId, AutomationWorkflowStatus status,
            String search, Pageable pageable) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }

        Page<AutomationWorkflow> page;
        boolean hasSearch = StringUtils.hasText(search);

        if (hasSearch) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            if (status != null) {
                page = workflowRepository.searchByCompanyIdAndStatusAndPattern(companyId, status, pattern, pageable);
            } else {
                page = workflowRepository.searchByCompanyIdAndPattern(companyId, pattern, pageable);
            }
        } else {
            if (status != null) {
                page = workflowRepository.findByCompanyIdAndStatusAndIsDeletedFalse(companyId, status, pageable);
            } else {
                page = workflowRepository.findByCompanyIdAndIsDeletedFalse(companyId, pageable);
            }
        }

        return page.map(this::toWorkflowResponse);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse updateDraft(UUID id, UUID companyId, UpdateAutomationWorkflowDraftRequest request,
            UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
            if (request.getDraftGraph() != null) {
                securityService.validateGraphQuotas(request.getDraftGraph());
            }
        }

        AutomationWorkflow workflow = findWorkflow(id, companyId);

        if (workflow.getStatus() == AutomationWorkflowStatus.ARCHIVED) {
            throw new WorkflowValidationException("Cannot update an archived workflow.");
        }

        if (StringUtils.hasText(request.getName()) && !request.getName().trim().equalsIgnoreCase(workflow.getName())) {
            if (workflowRepository.existsByCompanyIdAndNameAndIdNotAndIsDeletedFalse(companyId,
                    request.getName().trim(), id)) {
                throw new WorkflowValidationException(
                        "Another workflow with name '" + request.getName().trim() + "' already exists.");
            }
            workflow.setName(request.getName().trim());
        }

        if (request.getDescription() != null) {
            workflow.setDescription(request.getDescription());
        }
        if (request.getTriggerType() != null) {
            workflow.setTriggerType(request.getTriggerType());
        }
        if (request.getTriggerConfig() != null) {
            workflow.setTriggerConfig(request.getTriggerConfig());
        }
        if (request.getDraftGraph() != null) {
            validateJsonSyntax(request.getDraftGraph(), "draftGraph");
            workflow.setDraftGraph(request.getDraftGraph());
        }

        workflow.setUpdatedBy(userId);
        workflow.setUpdatedByUsername(username);
        workflow.setUpdatedAt(LocalDateTime.now());

        AutomationWorkflow saved = workflowRepository.save(workflow);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_UPDATED,
                userId,
                username,
                "Updated draft graph for workflow: " + saved.getName(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationValidationResult validateWorkflow(UUID id, UUID companyId) {
        AutomationWorkflow workflow = findWorkflow(id, companyId);
        return validateGraphStructure(workflow.getDraftGraph());
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse publishWorkflow(UUID id, UUID companyId, PublishAutomationWorkflowRequest request,
            UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanPublish(companyId);
        }

        AutomationWorkflow workflow = findWorkflow(id, companyId);

        if (workflow.getStatus() == AutomationWorkflowStatus.ARCHIVED) {
            throw new WorkflowValidationException("Cannot publish an archived workflow.");
        }

        if (securityService != null) {
            securityService.validateGraphQuotas(workflow.getDraftGraph());
        }

        AutomationValidationResult validation = validateGraphStructure(workflow.getDraftGraph());
        if (!validation.isValid()) {
            throw new WorkflowValidationException(
                    "Workflow validation failed: " + String.join("; ", validation.getErrors()));
        }

        int nextVersionNumber = (workflow.getPublishedVersion() != null ? workflow.getPublishedVersion() : 0) + 1;

        AutomationWorkflowVersion version = AutomationWorkflowVersion.builder()
                .companyId(companyId)
                .workflow(workflow)
                .versionNumber(nextVersionNumber)
                .publishedGraph(workflow.getDraftGraph())
                .triggerType(workflow.getTriggerType())
                .triggerConfig(workflow.getTriggerConfig())
                .changeSummary(request != null ? request.getChangeSummary() : "Published version " + nextVersionNumber)
                .publishedBy(userId)
                .publishedByUsername(username)
                .publishedAt(LocalDateTime.now())
                .build();

        versionRepository.save(version);

        workflow.setPublishedVersion(nextVersionNumber);
        if (request == null || request.isActivateImmediately()) {
            workflow.setStatus(AutomationWorkflowStatus.ACTIVE);
        }
        workflow.setUpdatedBy(userId);
        workflow.setUpdatedByUsername(username);
        workflow.setUpdatedAt(LocalDateTime.now());

        AutomationWorkflow saved = workflowRepository.save(workflow);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_PUBLISHED,
                userId,
                username,
                "Published version " + nextVersionNumber + " of workflow: " + saved.getName(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse archiveWorkflow(UUID id, UUID companyId, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanAdminister(companyId);
        }
        AutomationWorkflow workflow = findWorkflow(id, companyId);

        workflow.setStatus(AutomationWorkflowStatus.ARCHIVED);
        workflow.setIsDeleted(true);
        workflow.setDeletedAt(LocalDateTime.now());
        workflow.setDeletedBy(userId);
        workflow.setDeletedByUsername(username);
        workflow.setUpdatedAt(LocalDateTime.now());

        AutomationWorkflow saved = workflowRepository.save(workflow);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_ARCHIVED,
                userId,
                username,
                "Archived workflow: " + saved.getName(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse toggleActive(UUID id, UUID companyId, UUID userId, String username) {
        AutomationWorkflow workflow = findWorkflow(id, companyId);

        if (workflow.getStatus() == AutomationWorkflowStatus.ARCHIVED) {
            throw new WorkflowValidationException("Cannot toggle active status on an archived workflow.");
        }

        if (workflow.getStatus() == AutomationWorkflowStatus.ACTIVE) {
            workflow.setStatus(AutomationWorkflowStatus.INACTIVE);
        } else {
            if (workflow.getPublishedVersion() == null) {
                throw new WorkflowValidationException("Workflow must be published at least once before activation.");
            }
            workflow.setStatus(AutomationWorkflowStatus.ACTIVE);
        }

        workflow.setUpdatedBy(userId);
        workflow.setUpdatedByUsername(username);
        workflow.setUpdatedAt(LocalDateTime.now());

        AutomationWorkflow saved = workflowRepository.save(workflow);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                saved.getStatus() == AutomationWorkflowStatus.ACTIVE
                        ? AutomationAuditEventType.WORKFLOW_ACTIVATED
                        : AutomationAuditEventType.WORKFLOW_DEACTIVATED,
                userId,
                username,
                "Changed workflow status to " + saved.getStatus(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse duplicateWorkflow(UUID id, UUID companyId, String newName, UUID userId,
            String username) {
        AutomationWorkflow source = findWorkflow(id, companyId);

        String targetName = StringUtils.hasText(newName)
                ? newName.trim()
                : source.getName() + " (Copy " + System.currentTimeMillis() % 1000 + ")";

        if (workflowRepository.existsByCompanyIdAndNameAndIsDeletedFalse(companyId, targetName)) {
            throw new WorkflowValidationException("A workflow with name '" + targetName + "' already exists.");
        }

        AutomationWorkflow duplicate = AutomationWorkflow.builder()
                .companyId(companyId)
                .name(targetName)
                .description(source.getDescription() != null ? "Copy of " + source.getDescription() : "Copy")
                .status(AutomationWorkflowStatus.DRAFT)
                .triggerType(source.getTriggerType())
                .triggerConfig(source.getTriggerConfig())
                .draftGraph(source.getDraftGraph())
                .publishedVersion(null)
                .version(0L)
                .build();

        duplicate.setCreatedBy(userId);
        duplicate.setCreatedByUsername(username);
        duplicate.setUpdatedBy(userId);
        duplicate.setUpdatedByUsername(username);
        duplicate.setCreatedAt(LocalDateTime.now());
        duplicate.setUpdatedAt(LocalDateTime.now());
        duplicate.setIsDeleted(false);

        AutomationWorkflow saved = workflowRepository.save(duplicate);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_CREATED,
                userId,
                username,
                "Duplicated workflow from ID " + id + " to new workflow: " + saved.getName(),
                null,
                null);

        return toWorkflowResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AutomationWorkflowVersionResponse> getWorkflowVersions(UUID id, UUID companyId, Pageable pageable) {
        findWorkflow(id, companyId); // Validate existence and company isolation
        return versionRepository.findByWorkflow_IdAndCompanyIdOrderByVersionNumberDesc(id, companyId, pageable)
                .map(this::toVersionResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationWorkflowVersionResponse getWorkflowVersion(UUID id, Integer versionNumber, UUID companyId) {
        AutomationWorkflowVersion version = versionRepository
                .findByWorkflow_IdAndVersionNumberAndCompanyId(id, versionNumber, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Workflow version " + versionNumber + " not found for workflow ID: " + id));
        return toVersionResponse(version);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse rollbackToVersion(UUID id, Integer versionNumber, UUID companyId, UUID userId,
            String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
        }
        AutomationWorkflow workflow = findWorkflow(id, companyId);
        AutomationWorkflowVersion version = versionRepository
                .findByWorkflow_IdAndVersionNumberAndCompanyId(id, versionNumber, companyId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Workflow version " + versionNumber + " not found for workflow ID: " + id));

        workflow.setDraftGraph(version.getPublishedGraph());
        workflow.setUpdatedBy(userId);
        workflow.setUpdatedByUsername(username);
        workflow.setUpdatedAt(LocalDateTime.now());

        AutomationWorkflow saved = workflowRepository.save(workflow);

        auditService.recordEvent(
                companyId,
                saved.getId(),
                null,
                AutomationAuditEventType.WORKFLOW_ROLLBACK,
                userId,
                username,
                "Rolled back draft graph of workflow: " + saved.getName() + " to version " + versionNumber,
                null,
                null);

        return toWorkflowResponse(saved);
    }

    private AutomationWorkflow findWorkflow(UUID id, UUID companyId) {
        return workflowRepository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationWorkflow not found with ID: " + id));
    }

    private void validateJsonSyntax(String json, String fieldName) {
        try {
            objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new WorkflowValidationException("Invalid JSON syntax in " + fieldName + ": " + ex.getMessage());
        }
    }

    private AutomationValidationResult validateGraphStructure(String graphJson) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!StringUtils.hasText(graphJson)) {
            errors.add("Graph payload is empty");
            return AutomationValidationResult.failure(errors);
        }

        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodes = root.get("nodes");
            JsonNode edges = root.get("edges");

            if (nodes == null || !nodes.isArray() || nodes.isEmpty()) {
                errors.add("Workflow graph must contain at least one node.");
                return AutomationValidationResult.failure(errors);
            }

            Set<String> nodeIds = new HashSet<>();
            String triggerNodeId = null;
            int triggerCount = 0;

            for (JsonNode node : nodes) {
                JsonNode idNode = node.get("id");
                if (idNode == null || !StringUtils.hasText(idNode.asText())) {
                    errors.add("Each node must have a unique, non-empty 'id'.");
                    continue;
                }
                String nodeId = idNode.asText();
                if (!nodeIds.add(nodeId)) {
                    errors.add("Duplicate node ID detected: " + nodeId);
                }

                String type = node.path("type").asText("");
                String nodeType = node.path("data").path("nodeType").asText("");
                if (type.toLowerCase().contains("trigger") || nodeType.toLowerCase().contains("trigger")) {
                    triggerCount++;
                    if (triggerNodeId == null) {
                        triggerNodeId = nodeId;
                    }
                }
            }

            if (triggerCount == 0) {
                errors.add("Workflow must contain at least one Trigger node.");
            } else if (triggerCount > 1) {
                warnings.add("Multiple trigger nodes detected. Ensure branch flow is intentional.");
            }

            int edgeCount = 0;
            if (edges != null && edges.isArray()) {
                edgeCount = edges.size();
                for (JsonNode edge : edges) {
                    String source = edge.path("source").asText();
                    String target = edge.path("target").asText();

                    if (!nodeIds.contains(source)) {
                        errors.add("Edge source '" + source + "' does not exist in graph nodes.");
                    }
                    if (!nodeIds.contains(target)) {
                        errors.add("Edge target '" + target + "' does not exist in graph nodes.");
                    }
                    if (StringUtils.hasText(source) && source.equals(target)) {
                        errors.add(
                                "Self-loop edge detected on node '" + source + "'. Recursive loops are not permitted.");
                    }
                }
            }

            if (!errors.isEmpty()) {
                return AutomationValidationResult.failure(errors);
            }

            AutomationValidationResult result = AutomationValidationResult.success(nodeIds.size(), edgeCount,
                    triggerNodeId);
            result.setWarnings(warnings);
            return result;

        } catch (Exception ex) {
            errors.add("Corrupted graph JSON: " + ex.getMessage());
            return AutomationValidationResult.failure(errors);
        }
    }

    private AutomationWorkflowResponse toWorkflowResponse(AutomationWorkflow w) {
        return AutomationWorkflowResponse.builder()
                .id(w.getId())
                .companyId(w.getCompanyId())
                .name(w.getName())
                .description(w.getDescription())
                .status(w.getStatus())
                .triggerType(w.getTriggerType())
                .triggerConfig(w.getTriggerConfig())
                .draftGraph(w.getDraftGraph())
                .publishedVersion(w.getPublishedVersion())
                .version(w.getVersion())
                .createdAt(w.getCreatedAt())
                .updatedAt(w.getUpdatedAt())
                .createdBy(w.getCreatedBy())
                .createdByUsername(w.getCreatedByUsername())
                .updatedBy(w.getUpdatedBy())
                .updatedByUsername(w.getUpdatedByUsername())
                .build();
    }

    private AutomationWorkflowVersionResponse toVersionResponse(AutomationWorkflowVersion v) {
        return AutomationWorkflowVersionResponse.builder()
                .id(v.getId())
                .workflowId(v.getWorkflow().getId())
                .companyId(v.getCompanyId())
                .versionNumber(v.getVersionNumber())
                .publishedGraph(v.getPublishedGraph())
                .triggerType(v.getTriggerType())
                .triggerConfig(v.getTriggerConfig())
                .changeSummary(v.getChangeSummary())
                .publishedBy(v.getPublishedBy())
                .publishedByUsername(v.getPublishedByUsername())
                .publishedAt(v.getPublishedAt())
                .build();
    }
}
