package com.erp.workflow.automation.service.impl;

import com.erp.workflow.automation.dto.request.CreateAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishAutomationWorkflowRequest;
import com.erp.workflow.automation.dto.request.PublishDomainEventRequest;
import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.request.UpdateAutomationWorkflowDraftRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.dto.response.AutomationValidationResult;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.dto.response.AutomationWorkflowVersionResponse;
import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.runtime.DurableExecutionCoordinator;
import com.erp.workflow.automation.entity.AutomationWorkflow;
import com.erp.workflow.automation.entity.AutomationWorkflowVersion;
import com.erp.workflow.automation.enums.AutomationAuditEventType;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.AutomationWorkflowRepository;
import com.erp.workflow.automation.repository.AutomationWorkflowVersionRepository;
import com.erp.workflow.automation.security.AutomationSecurityService;
import com.erp.workflow.automation.service.AutomationAuditService;
import com.erp.workflow.automation.service.AutomationExecutionHistoryService;
import com.erp.workflow.automation.service.AutomationWorkflowService;
import com.erp.workflow.automation.service.SystemAdminAutomationTemplateService;
import com.erp.workflow.exception.ResourceNotFoundException;
import com.erp.workflow.exception.WorkflowValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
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

    @Autowired(required = false)
    private AutomationExecutionHistoryService executionHistoryService;

    @Autowired(required = false)
    private DurableExecutionCoordinator executionCoordinator;

    @Autowired(required = false)
    private RestrictedExpressionEvaluator expressionEvaluator;

    @Autowired(required = false)
    @Lazy
    private SystemAdminAutomationTemplateService systemAdminTemplateService;

    public void setSystemAdminTemplateService(SystemAdminAutomationTemplateService systemAdminTemplateService) {
        this.systemAdminTemplateService = systemAdminTemplateService;
    }

    public void setExpressionEvaluator(RestrictedExpressionEvaluator expressionEvaluator) {
        this.expressionEvaluator = expressionEvaluator;
    }

    private RestrictedExpressionEvaluator getExpressionEvaluator() {
        if (expressionEvaluator == null) {
            expressionEvaluator = new RestrictedExpressionEvaluator();
        }
        return expressionEvaluator;
    }

    public void setSecurityService(AutomationSecurityService securityService) {
        this.securityService = securityService;
    }

    public void setExecutionHistoryService(AutomationExecutionHistoryService executionHistoryService) {
        this.executionHistoryService = executionHistoryService;
    }

    public void setExecutionCoordinator(DurableExecutionCoordinator executionCoordinator) {
        this.executionCoordinator = executionCoordinator;
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse createWorkflow(CreateAutomationWorkflowRequest request, UUID companyId, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
            securityService.validateGraphQuotas(request.getDraftGraph());
        }

        if (!StringUtils.hasText(request.getName())) {
            throw new WorkflowValidationException("Workflow name is required");
        }
        if (workflowRepository.existsByCompanyIdAndNameAndIsDeletedFalse(companyId, request.getName().trim())) {
            throw new WorkflowValidationException("A workflow with name '" + request.getName().trim() + "' already exists in this company.");
        }

        String initialGraph = StringUtils.hasText(request.getDraftGraph()) ? request.getDraftGraph() : "{\"nodes\":[],\"edges\":[]}";

        AutomationWorkflow entity = AutomationWorkflow.builder()
                .companyId(companyId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .status(AutomationWorkflowStatus.DRAFT)
                .triggerType(request.getTriggerType() != null ? request.getTriggerType() : com.erp.workflow.automation.enums.AutomationTriggerType.MANUAL)
                .triggerConfig(request.getTriggerConfig())
                .draftGraph(initialGraph)
                .folderName(StringUtils.hasText(request.getFolderName()) ? request.getFolderName().trim() : null)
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
                null
        );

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
    @Transactional
    public Page<AutomationWorkflowResponse> listWorkflows(UUID companyId, AutomationWorkflowStatus status, String search, Pageable pageable) {
        if (securityService != null) {
            securityService.checkCanRead(companyId);
        }
        ensureCompanyDefaultsProvisionedQuietly(companyId);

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

    private void ensureCompanyDefaultsProvisionedQuietly(UUID companyId) {
        if (systemAdminTemplateService == null || companyId == null) {
            return;
        }
        try {
            systemAdminTemplateService.provisionDefaultWorkflowsForCompany(companyId);
        } catch (Exception ex) {
            log.warn("Non-blocking failure auto-provisioning default workflows for company {}: {}",
                    companyId, ex.getMessage());
        }
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse updateDraft(UUID id, UUID companyId, UpdateAutomationWorkflowDraftRequest request, UUID userId, String username) {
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
            if (workflowRepository.existsByCompanyIdAndNameAndIdNotAndIsDeletedFalse(companyId, request.getName().trim(), id)) {
                throw new WorkflowValidationException("Another workflow with name '" + request.getName().trim() + "' already exists.");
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
        if (request.getFolderName() != null) {
            workflow.setFolderName(StringUtils.hasText(request.getFolderName()) ? request.getFolderName().trim() : null);
        }
        if (request.getDraftGraph() != null) {
            validateJsonSyntax(request.getDraftGraph(), "draftGraph");
            workflow.setDraftGraph(request.getDraftGraph());
            syncTriggerMetadataFromGraph(workflow, request.getDraftGraph(), request.getTriggerType() == null, request.getTriggerConfig() == null);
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
                null
        );

        return toWorkflowResponse(saved);
    }


    @Override
    @Transactional
    public AutomationWorkflowResponse updateFolder(UUID id, UUID companyId, String folderName, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
        }
        AutomationWorkflow workflow = findWorkflow(id, companyId);
        String trimmed = StringUtils.hasText(folderName) ? folderName.trim() : null;
        if (trimmed != null && trimmed.length() > 100) {
            throw new WorkflowValidationException("Folder name must not exceed 100 characters");
        }
        workflow.setFolderName(trimmed);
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
                "Moved workflow '" + saved.getName() + "' to folder: " + (trimmed != null ? trimmed : "General"),
                null,
                null
        );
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
    public AutomationWorkflowResponse publishWorkflow(UUID id, UUID companyId, PublishAutomationWorkflowRequest request, UUID userId, String username) {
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
            throw new WorkflowValidationException("Workflow validation failed: " + String.join("; ", validation.getErrors()));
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
                null
        );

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
                null
        );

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
                null
        );

        return toWorkflowResponse(saved);
    }


    @Override
    @Transactional
    public AutomationWorkflowResponse duplicateWorkflow(UUID id, UUID companyId, String newName, UUID userId, String username) {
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
                null
        );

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
        AutomationWorkflowVersion version = versionRepository.findByWorkflow_IdAndVersionNumberAndCompanyId(id, versionNumber, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow version " + versionNumber + " not found for workflow ID: " + id));
        return toVersionResponse(version);
    }

    @Override
    @Transactional
    public AutomationWorkflowResponse rollbackToVersion(UUID id, Integer versionNumber, UUID companyId, UUID userId, String username) {
        if (securityService != null) {
            securityService.checkCanWrite(companyId);
        }
        AutomationWorkflow workflow = findWorkflow(id, companyId);
        AutomationWorkflowVersion version = versionRepository.findByWorkflow_IdAndVersionNumberAndCompanyId(id, versionNumber, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow version " + versionNumber + " not found for workflow ID: " + id));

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
                null
        );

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
                        errors.add("Self-loop edge detected on node '" + source + "'. Recursive loops are not permitted.");
                    }
                }
            }

            if (!errors.isEmpty()) {
                return AutomationValidationResult.failure(errors);
            }

            AutomationValidationResult result = AutomationValidationResult.success(nodeIds.size(), edgeCount, triggerNodeId);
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
                .isSystemTemplate(w.isSystemTemplate())
                .templateKey(w.getTemplateKey())
                .sourceTemplateId(w.getSourceTemplateId())
                .folderName(w.getFolderName())
                .systemDefault(!w.isSystemTemplate() && w.getSourceTemplateId() != null)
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

    @Override
    @Transactional
    public List<AutomationExecutionResponse> triggerWorkflowsByEvent(UUID companyId, PublishDomainEventRequest request, UUID userId, String username) {
        if (companyId == null) {
            throw new WorkflowValidationException("companyId is required to publish domain events");
        }
        if (request == null || !StringUtils.hasText(request.getEventName())) {
            throw new WorkflowValidationException("eventName is required");
        }

        String eventName = request.getEventName().trim();
        String docType = request.getDocumentType() != null ? request.getDocumentType().trim() : null;

        log.info("Evaluating domain event for company {}: eventName={}, docType={}, docId={}",
                companyId, eventName, docType, request.getDocumentId());

        ensureCompanyDefaultsProvisionedQuietly(companyId);
        // Find all active workflows for this company
        List<AutomationWorkflow> activeWorkflows = workflowRepository.findByCompanyIdAndStatusAndIsDeletedFalse(
                companyId, AutomationWorkflowStatus.ACTIVE);

        // Prepare trigger payload once so filterExpression and execution share identical context
        Map<String, Object> payloadMap = new HashMap<>();
        if (request.getPayload() != null) {
            payloadMap.putAll(request.getPayload());
        }
        payloadMap.put("eventName", eventName);
        if (docType != null) payloadMap.put("documentType", docType);
        if (request.getDocumentId() != null) payloadMap.put("documentId", request.getDocumentId());
        if (request.getDocumentNumber() != null) payloadMap.put("documentNumber", request.getDocumentNumber());
        if (request.getSourceService() != null) payloadMap.put("sourceService", request.getSourceService());
        if (userId != null) {
            payloadMap.putIfAbsent("createdById", userId.toString());
            payloadMap.putIfAbsent("createdByUserId", userId.toString());
            payloadMap.putIfAbsent("initiatedBy", userId.toString());
        }
        if (StringUtils.hasText(username) && !"system".equalsIgnoreCase(username.trim())) {
            payloadMap.putIfAbsent("createdByName", username.trim());
            payloadMap.putIfAbsent("initiatedByName", username.trim());
        }
        payloadMap.put("publishedAt", LocalDateTime.now().toString());

        List<AutomationWorkflow> matchingWorkflows = new ArrayList<>();
        for (AutomationWorkflow workflow : activeWorkflows) {
            if (matchesEventTrigger(workflow, eventName, docType, payloadMap)) {
                matchingWorkflows.add(workflow);
            }
        }

        log.info("Found {} matching active automation workflows for event '{}' in company {}",
                matchingWorkflows.size(), eventName, companyId);

        List<AutomationExecutionResponse> executions = new ArrayList<>();
        if (executionHistoryService == null) {
            log.warn("AutomationExecutionHistoryService not available to execute event workflows");
            return executions;
        }

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payloadMap);
        } catch (Exception e) {
            payloadJson = "{\"eventName\":\"" + eventName + "\"}";
        }

        for (AutomationWorkflow workflow : matchingWorkflows) {
            try {
                TriggerAutomationExecutionRequest triggerReq = TriggerAutomationExecutionRequest.builder()
                        .triggerSource(AutomationTriggerSource.ERP_EVENT)
                        .triggerPayload(payloadJson)
                        .idempotencyKey(UUID.randomUUID().toString())
                        .build();

                AutomationExecutionResponse execResponse = executionHistoryService.triggerInternalEventExecution(
                        workflow.getId(), companyId, triggerReq, userId, username);

                // Start durable execution run if coordinator is present
                if (executionCoordinator != null && execResponse != null && execResponse.getId() != null) {
                    try {
                        executionCoordinator.executeRun(execResponse.getId(), companyId);
                        // Reload execution with updated status and duration
                        execResponse = executionHistoryService.getExecution(execResponse.getId(), companyId);
                    } catch (Exception execEx) {
                        log.error("Execution failed for workflow {} run {}: {}", workflow.getId(), execResponse.getId(), execEx.getMessage(), execEx);
                        AutomationExecutionResponse failedResp = executionHistoryService.markExecutionFailed(
                                execResponse.getId(), companyId, execEx.getMessage());
                        if (failedResp != null) {
                            execResponse = failedResp;
                        }
                    }
                }

                if (execResponse != null) {
                    executions.add(execResponse);
                }
            } catch (Exception ex) {
                log.error("Failed to trigger execution for workflow {}: {}", workflow.getId(), ex.getMessage(), ex);
            }
        }

        return executions;
    }

    private boolean matchesEventTrigger(AutomationWorkflow workflow, String eventName, String docType, Map<String, Object> payloadMap) {
        String graphJson = resolveActiveGraphJson(workflow);
        JsonNode graphTriggerConfig = extractEventTriggerConfigFromGraph(graphJson);
        boolean graphIsEventTrigger = graphTriggerConfig != null || isGraphEventTrigger(graphJson);

        // Must be an event trigger type
        if (workflow.getTriggerType() != null && workflow.getTriggerType() != AutomationTriggerType.ERP_EVENT) {
            if (!graphIsEventTrigger) {
                return false;
            }
        }

        JsonNode storedTriggerConfig = parseJsonQuietly(workflow.getTriggerConfig());
        JsonNode effectiveConfig = hasEventCriteria(storedTriggerConfig) ? storedTriggerConfig
                : (graphTriggerConfig != null ? graphTriggerConfig : storedTriggerConfig);

        // Evaluate optional trigger filterExpression from either config source
        String filterExpression = resolveFilterExpression(storedTriggerConfig, graphTriggerConfig);
        if (StringUtils.hasText(filterExpression)) {
            Map<String, Object> evalCtx = new HashMap<>();
            evalCtx.put("$trigger", payloadMap != null ? payloadMap : Collections.emptyMap());
            evalCtx.put("trigger", payloadMap != null ? payloadMap : Collections.emptyMap());
            boolean filterMatched = getExpressionEvaluator().evaluateCondition(filterExpression, evalCtx);
            if (!filterMatched) {
                log.debug("Workflow {} skipped because trigger filterExpression '{}' evaluated to false",
                        workflow.getId(), filterExpression);
                return false;
            }
        }

        if (effectiveConfig != null && effectiveConfig.isObject()) {
            String configuredEvent = effectiveConfig.hasNonNull("eventName") ? effectiveConfig.get("eventName").asText() :
                    (effectiveConfig.hasNonNull("eventType") ? effectiveConfig.get("eventType").asText() : null);
            String configuredDocType = effectiveConfig.hasNonNull("documentType") ? effectiveConfig.get("documentType").asText() : null;

            if (!StringUtils.hasText(configuredEvent) && !StringUtils.hasText(configuredDocType)) {
                return graphIsEventTrigger || workflow.getTriggerType() == AutomationTriggerType.ERP_EVENT;
            }
            if (StringUtils.hasText(configuredEvent) && isEventNameMatching(configuredEvent, eventName)) {
                return true;
            }
            if (StringUtils.hasText(configuredDocType) && docType != null && configuredDocType.equalsIgnoreCase(docType)) {
                return true;
            }
            return false;
        }

        // Default to match if triggerType is ERP_EVENT and no restrictive configuration
        return graphIsEventTrigger || workflow.getTriggerType() == AutomationTriggerType.ERP_EVENT;
    }

    private String resolveActiveGraphJson(AutomationWorkflow workflow) {
        if (workflow.getPublishedVersion() != null && versionRepository != null && workflow.getId() != null) {
            try {
                Optional<AutomationWorkflowVersion> versionOpt = versionRepository
                        .findByWorkflow_IdAndVersionNumberAndCompanyId(
                                workflow.getId(), workflow.getPublishedVersion(), workflow.getCompanyId());
                if (versionOpt.isPresent() && StringUtils.hasText(versionOpt.get().getPublishedGraph())) {
                    return versionOpt.get().getPublishedGraph();
                }
            } catch (Exception ignored) {}
        }
        return workflow.getDraftGraph();
    }

    private void syncTriggerMetadataFromGraph(AutomationWorkflow workflow, String graphJson,
                                              boolean syncTriggerType, boolean syncTriggerConfig) {
        if (!StringUtils.hasText(graphJson)) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodes = root.get("nodes");
            if (nodes == null || !nodes.isArray()) {
                return;
            }
            for (JsonNode n : nodes) {
                String nodeType = resolveNodeType(n);
                if (nodeType.toLowerCase().startsWith("trigger")) {
                    if (syncTriggerType) {
                        AutomationTriggerType derived = mapNodeTypeToTriggerType(nodeType);
                        if (derived != null) {
                            workflow.setTriggerType(derived);
                        }
                    }
                    if (syncTriggerConfig) {
                        JsonNode cfg = resolveNodeConfig(n);
                        if (cfg != null && cfg.isObject()) {
                            workflow.setTriggerConfig(objectMapper.writeValueAsString(cfg));
                        }
                    }
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private AutomationTriggerType mapNodeTypeToTriggerType(String nodeType) {
        String lower = nodeType.toLowerCase();
        if (lower.contains("event")) return AutomationTriggerType.ERP_EVENT;
        if (lower.contains("webhook")) return AutomationTriggerType.WEBHOOK;
        if (lower.contains("schedule")) return AutomationTriggerType.SCHEDULE;
        if (lower.contains("manual")) return AutomationTriggerType.MANUAL;
        return null;
    }

    private boolean isGraphEventTrigger(String graphJson) {
        return extractEventTriggerConfigFromGraph(graphJson) != null || hasTriggerEventNode(graphJson);
    }

    private boolean hasTriggerEventNode(String graphJson) {
        if (!StringUtils.hasText(graphJson)) return false;
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodes = root.get("nodes");
            if (nodes != null && nodes.isArray()) {
                for (JsonNode n : nodes) {
                    if ("trigger:event".equalsIgnoreCase(resolveNodeType(n))) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private JsonNode extractEventTriggerConfigFromGraph(String graphJson) {
        if (!StringUtils.hasText(graphJson)) return null;
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodes = root.get("nodes");
            if (nodes != null && nodes.isArray()) {
                for (JsonNode n : nodes) {
                    if ("trigger:event".equalsIgnoreCase(resolveNodeType(n))) {
                        return resolveNodeConfig(n);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String resolveNodeType(JsonNode n) {
        if (n == null) return "";
        String directType = n.path("type").asText("");
        String dataNodeType = n.path("data").path("nodeType").asText("");
        if (StringUtils.hasText(dataNodeType)) {
            return dataNodeType;
        }
        String cfgNodeType = n.path("configuration").path("nodeType").asText("");
        if (StringUtils.hasText(cfgNodeType)) {
            return cfgNodeType;
        }
        return directType;
    }

    private JsonNode resolveNodeConfig(JsonNode n) {
        if (n == null) return null;
        JsonNode cfg = n.get("configuration");
        if (cfg != null && cfg.isObject()) {
            return cfg;
        }
        JsonNode dataCfg = n.path("data").get("configuration");
        return (dataCfg != null && dataCfg.isObject()) ? dataCfg : null;
    }

    private JsonNode parseJsonQuietly(String json) {
        if (!StringUtils.hasText(json)) return null;
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    private boolean hasEventCriteria(JsonNode config) {
        if (config == null || !config.isObject()) return false;
        return config.hasNonNull("eventName") || config.hasNonNull("eventType") || config.hasNonNull("documentType");
    }

    private String resolveFilterExpression(JsonNode primary, JsonNode secondary) {
        if (primary != null && primary.hasNonNull("filterExpression") && StringUtils.hasText(primary.get("filterExpression").asText())) {
            return primary.get("filterExpression").asText();
        }
        if (secondary != null && secondary.hasNonNull("filterExpression") && StringUtils.hasText(secondary.get("filterExpression").asText())) {
            return secondary.get("filterExpression").asText();
        }
        return null;
    }

    private boolean isEventNameMatching(String pattern, String eventName) {
        if (!StringUtils.hasText(pattern) || "*".equals(pattern)) {
            return true;
        }
        if (!StringUtils.hasText(eventName)) {
            return false;
        }
        String eNorm = eventName.trim().replace('.', '_').replace('-', '_');
        for (String part : pattern.split(",")) {
            String trimmed = part.trim();
            if (!StringUtils.hasText(trimmed)) {
                continue;
            }
            if ("*".equals(trimmed) || trimmed.equalsIgnoreCase(eventName.trim())) {
                return true;
            }
            String pNorm = trimmed.replace('.', '_').replace('-', '_');
            if (pNorm.equalsIgnoreCase(eNorm)) {
                return true;
            }
            String pStripped = pNorm.toUpperCase().startsWith("CRM_") ? pNorm.substring(4) : pNorm;
            String eStripped = eNorm.toUpperCase().startsWith("CRM_") ? eNorm.substring(4) : eNorm;
            if (pStripped.equalsIgnoreCase(eStripped)
                    && ("LEAD_CREATED".equalsIgnoreCase(pStripped)
                    || "OPPORTUNITY_STAGE_CHANGED".equalsIgnoreCase(pStripped)
                    || "LEAD_CONVERTED".equalsIgnoreCase(pStripped))) {
                return true;
            }
        }
        return false;
    }
}
