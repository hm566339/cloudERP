package com.erp.workflow.service.impl;

import com.erp.workflow.callback.WorkflowCallbackService;
import com.erp.workflow.dto.request.*;
import com.erp.workflow.dto.response.*;
import com.erp.workflow.entity.*;
import com.erp.workflow.enums.*;
import com.erp.workflow.exception.*;
import com.erp.workflow.repository.*;
import com.erp.workflow.security.CurrentUserContext;
import com.erp.workflow.security.SecurityUtils;
import com.erp.workflow.service.WorkflowDefinitionService;
import com.erp.workflow.service.WorkflowExecutionService;
import com.erp.workflow.service.WorkflowFormSchemaService;
import com.erp.workflow.service.WorkflowNotificationService;
import com.erp.workflow.service.WorkflowSlaService;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowExecutionServiceImpl implements WorkflowExecutionService {

    private final WorkflowTransactionRepository transactionRepository;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowStageRepository stageRepository;
    private final WorkflowApproverRepository approverRepository;
    private final WorkflowTaskRepository taskRepository;
    private final WorkflowActionRepository actionRepository;
    private final WorkflowCommentRepository commentRepository;
    private final WorkflowAttachmentRepository attachmentRepository;
    private final WorkflowCallbackService callbackService;
    private final WorkflowNotificationService notificationService;
    private final WorkflowSlaService slaService;
    private final WorkflowDefinitionService definitionService;
    private final WorkflowFormSchemaService formSchemaService;

    @Autowired(required = false)
    @Lazy
    private com.erp.workflow.automation.service.AutomationWorkflowService automationWorkflowService;

    @org.springframework.beans.factory.annotation.Value("${services.hrms.url:http://localhost:8087}")
    private String hrmsServiceUrl;

    @org.springframework.beans.factory.annotation.Value("${services.hrms.callback-path:/api/hr/workflow/callback}")
    private String hrmsCallbackPath;

    public void setAutomationWorkflowService(com.erp.workflow.automation.service.AutomationWorkflowService automationWorkflowService) {
        this.automationWorkflowService = automationWorkflowService;
    }

    @Override
    @Transactional
    public WorkflowTransactionResponse submitWorkflow(SubmitWorkflowRequest request) {
        // Check for existing active transaction for this document
        Optional<WorkflowTransaction> existingOpt = transactionRepository
                .findByCompanyIdAndDocumentTypeAndDocumentIdAndIsDeletedFalse(
                        request.getCompanyId(), request.getDocumentType(), request.getDocumentId());

        if (existingOpt.isPresent()) {
            WorkflowTransaction existing = existingOpt.get();
            if ("PENDING".equals(existing.getStatus())) {
                throw new WorkflowValidationException("An active workflow already exists for document " +
                        request.getDocumentType() + " (" + request.getDocumentId() + ") in status PENDING.");
            }
        }

        // Resolve workflow definition
        final WorkflowDefinition definition;
        if (request.getWorkflowDefinitionId() != null) {
            definition = definitionRepository
                    .findByIdAndCompanyIdAndIsDeletedFalse(request.getWorkflowDefinitionId(), request.getCompanyId())
                    .orElseThrow(() -> new ResourceNotFoundException("WorkflowDefinition", "id",
                            request.getWorkflowDefinitionId()));
        } else {
            List<WorkflowDefinition> defs = StringUtils.hasText(request.getModuleName())
                    ? definitionRepository.findActiveByModuleAndDocumentType(request.getCompanyId(),
                            request.getModuleName(), request.getDocumentType())
                    : definitionRepository.findActiveByDocumentType(request.getCompanyId(), request.getDocumentType());

            // If moduleName was specified but no direct match, check definitions by
            // documentType that are compatible with the requested module
            if (defs.isEmpty() && StringUtils.hasText(request.getModuleName())) {
                List<WorkflowDefinition> candidateDefs = definitionRepository
                        .findActiveByDocumentType(request.getCompanyId(), request.getDocumentType());
                defs = candidateDefs.stream()
                        .filter(d -> isModuleCompatible(request.getModuleName(), d.getModuleName(),
                                request.getDocumentType()))
                        .collect(Collectors.toList());
            }

            // Safe documentType alias for Quotation/Sales strictly bounded to SALES or
            // ACCOUNT modules
            if (defs.isEmpty() && "QUOTATION".equalsIgnoreCase(request.getDocumentType())) {
                String safeModule = StringUtils.hasText(request.getModuleName()) ? request.getModuleName() : "SALES";
                if ("SALES".equalsIgnoreCase(safeModule) || "ACCOUNT".equalsIgnoreCase(safeModule)) {
                    defs = definitionRepository.findActiveByModuleAndDocumentType(request.getCompanyId(), safeModule,
                            "SALES");
                    if (defs.isEmpty()) {
                        defs = definitionRepository.findActiveByDocumentType(request.getCompanyId(), "SALES").stream()
                                .filter(d -> isModuleCompatible(safeModule, d.getModuleName(), "SALES"))
                                .collect(Collectors.toList());
                    }
                }
            } else if (defs.isEmpty() && "SALES".equalsIgnoreCase(request.getDocumentType())) {
                String safeModule = StringUtils.hasText(request.getModuleName()) ? request.getModuleName() : "SALES";
                if ("SALES".equalsIgnoreCase(safeModule) || "ACCOUNT".equalsIgnoreCase(safeModule)) {
                    defs = definitionRepository.findActiveByModuleAndDocumentType(request.getCompanyId(), safeModule,
                            "QUOTATION");
                    if (defs.isEmpty()) {
                        defs = definitionRepository.findActiveByDocumentType(request.getCompanyId(), "QUOTATION")
                                .stream()
                                .filter(d -> isModuleCompatible(safeModule, d.getModuleName(), "QUOTATION"))
                                .collect(Collectors.toList());
                    }
                }
            }

            if (defs.isEmpty()) {
                throw new ResourceNotFoundException(
                        "No active WorkflowDefinition found for documentType: " + request.getDocumentType() +
                                (request.getModuleName() != null ? " in module: " + request.getModuleName() : ""));
            }
            definition = defs.get(0);
        }

        if (Boolean.FALSE.equals(definition.getIsActive())) {
            throw new WorkflowValidationException(
                    "Cannot submit workflow for inactive definition '" + definition.getWorkflowName() + "'.");
        }

        // Extract document amount for threshold evaluation
        java.math.BigDecimal docAmount = request.getAmount();
        if (docAmount == null && request.getMetadata() != null) {
            Object val = request.getMetadata().get("amount");
            if (val == null)
                val = request.getMetadata().get("totalAmount");
            if (val instanceof Number) {
                docAmount = java.math.BigDecimal.valueOf(((Number) val).doubleValue());
            } else if (val instanceof String && StringUtils.hasText((String) val)) {
                try {
                    docAmount = new java.math.BigDecimal(((String) val).replace(",", "").trim());
                } catch (Exception ignored) {
                }
            }
        }

        // Extract customer ID for customer scope evaluation
        UUID docCustomerId = request.getCustomerId();
        if (docCustomerId == null && request.getMetadata() != null) {
            Object val = request.getMetadata().get("customerId");
            if (val instanceof UUID) {
                docCustomerId = (UUID) val;
            } else if (val instanceof String && StringUtils.hasText((String) val)) {
                try {
                    docCustomerId = UUID.fromString((String) val);
                } catch (Exception ignored) {
                }
            }
        }

        // Validate customer applicability if scope is specific
        if ("specific".equalsIgnoreCase(definition.getCustomerScope())) {
            if (docCustomerId == null) {
                log.info(
                        "Workflow definition {} applies to specific customers, but submission has no customerId. Enforcing full approval sequence.",
                        definition.getWorkflowCode());
            }
        }

        // Determine if approval is required based on definition flag and threshold
        boolean approvalRequired = definition.getIsApprovalRequired() == null
                || Boolean.TRUE.equals(definition.getIsApprovalRequired());
        String autoApprovalReason = null;

        if (!approvalRequired) {
            autoApprovalReason = "Auto-approved: Approval is not required for this workflow configuration.";
        } else if (definition.getApprovalThreshold() != null
                && definition.getApprovalThreshold().compareTo(java.math.BigDecimal.ZERO) > 0) {
            if (docAmount != null && docAmount.compareTo(definition.getApprovalThreshold()) < 0) {
                approvalRequired = false;
                autoApprovalReason = "Auto-approved: Document amount (" + docAmount
                        + ") is below workflow approval threshold (" + definition.getApprovalThreshold() + ").";
            } else if (docAmount == null) {
                log.info(
                        "Workflow definition {} has approval threshold {}, but submission amount is null. Enforcing approval by safe default.",
                        definition.getWorkflowCode(), definition.getApprovalThreshold());
            }
        }

        // Get first active stage
        final String wfCode = definition.getWorkflowCode();
        List<WorkflowStage> stages = stageRepository
                .findByWorkflowDefinitionIdAndIsDeletedFalseOrderBySequenceNoAsc(definition.getId());
        WorkflowStage firstStage = stages.stream()
                .filter(s -> !Boolean.FALSE.equals(s.getIsActive()))
                .findFirst()
                .orElseThrow(() -> new WorkflowValidationException(
                        "Workflow definition " + wfCode + " has no active stages configured."));

        // Creator Authority Check: if creator already holds the target approverRole or a parent authority role,
        // auto-approve immediately and emit approved domain event so document is not stuck waiting.
        if (approvalRequired) {
            List<String> creatorRoles = resolveCreatorRoles(request);
            String targetApproverRole = resolveTargetApproverRole(request, firstStage);
            if (!creatorRoles.isEmpty() && SecurityUtils.hasAuthorityForRole(creatorRoles, targetApproverRole)) {
                approvalRequired = false;
                String actingRole = SecurityUtils.resolveParentAuthorityRole(creatorRoles)
                        .orElse(StringUtils.hasText(targetApproverRole) ? targetApproverRole : "APPROVER");
                autoApprovalReason = "Auto-approved: Creator holds " + actingRole + " authority"
                        + (StringUtils.hasText(targetApproverRole) ? " (satisfies " + targetApproverRole + ")" : "")
                        + ".";
            }
        }

        LocalDateTime now = LocalDateTime.now();
        String effectiveModule = request.getModuleName() != null ? request.getModuleName() : definition.getModuleName();
        String effectiveCallbackUrl = StringUtils.hasText(request.getCallbackUrl())
                ? request.getCallbackUrl()
                : ("HR".equalsIgnoreCase(effectiveModule) ? hrmsServiceUrl + hrmsCallbackPath : null);

        WorkflowTransaction transaction = WorkflowTransaction.builder()
                .companyId(request.getCompanyId())
                .workflowDefinition(definition)
                .moduleName(effectiveModule)
                .entityType(request.getEntityType())
                .entityId(request.getEntityId())
                .documentType(request.getDocumentType())
                .documentId(request.getDocumentId())
                .documentNumber(request.getDocumentNumber())
                .callbackUrl(effectiveCallbackUrl)
                .currentStage(firstStage)
                .status(approvalRequired ? "PENDING" : "APPROVED")
                .initiatedBy(request.getInitiatedBy())
                .initiatedByName(request.getInitiatedByName())
                .initiatedAt(now)
                .submittedAt(now)
                .completedAt(approvalRequired ? null : now)
                .version(0L)
                .build();

        transaction = transactionRepository.save(transaction);

        // Record initial submit action
        WorkflowAction initialAction = WorkflowAction.builder()
                .workflowTransaction(transaction)
                .actionType(WorkflowActionType.SUBMIT)
                .performedBy(request.getInitiatedBy())
                .performedByName(request.getInitiatedByName())
                .previousStatus(null)
                .newStatus(approvalRequired ? "PENDING" : "APPROVED")
                .comments(request.getComments())
                .createdAt(now)
                .build();
        actionRepository.save(initialAction);

        // Initial comment if provided
        if (StringUtils.hasText(request.getComments())) {
            WorkflowComment initialComment = WorkflowComment.builder()
                    .workflowTransaction(transaction)
                    .userId(request.getInitiatedBy())
                    .userName(request.getInitiatedByName())
                    .commentText(request.getComments())
                    .isInternal(false)
                    .createdAt(now)
                    .build();
            commentRepository.save(initialComment);
        }

        if (!approvalRequired) {
            // Record auto-approval action for complete immutable audit trail
            String reason = autoApprovalReason != null ? autoApprovalReason
                    : "Auto-approved: Approval is not required for this workflow configuration.";
            WorkflowAction approveAction = WorkflowAction.builder()
                    .workflowTransaction(transaction)
                    .actionType(WorkflowActionType.APPROVE)
                    .performedBy(request.getInitiatedBy())
                    .performedByName(request.getInitiatedByName() != null ? request.getInitiatedByName() + " (System)"
                            : "System")
                    .previousStatus("PENDING")
                    .newStatus("APPROVED")
                    .comments(reason)
                    .createdAt(now.plusNanos(1_000_000))
                    .build();
            actionRepository.save(approveAction);

            // Notify downstream business service via callback webhook
            callbackService.triggerCallback(transaction, "APPROVED", reason, request.getInitiatedBy(),
                    request.getInitiatedByName());
            publishPostApprovalAutomationEvent(transaction, "workflow.document.approved", "APPROVED", reason, request.getInitiatedBy(), request.getInitiatedByName());
            log.info("Workflow transaction {} auto-approved without tasks: {}", transaction.getId(), reason);
        } else {
            // Assign tasks for first stage
            assignTasksForStage(transaction, firstStage);
        }

        return mapToTransactionResponse(transaction);
    }

    private void assignTasksForStage(WorkflowTransaction transaction, WorkflowStage stage) {
        List<WorkflowApprover> approvers = approverRepository
                .findByWorkflowStageIdAndIsDeletedFalseOrderByApprovalOrderAsc(stage.getId());
        if (approvers.isEmpty()) {
            log.warn("Stage {} has no approvers configured!", stage.getStageCode());
            return;
        }

        LocalDateTime dueDate = slaService.calculateTaskDueDate(stage);
        LocalDateTime now = LocalDateTime.now();

        // If sequential, assign only to the first order approvers; if parallel, assign
        // to all
        int targetOrder = approvers.get(0).getApprovalOrder() != null ? approvers.get(0).getApprovalOrder() : 1;

        for (WorkflowApprover approver : approvers) {
            int approverOrder = approver.getApprovalOrder() != null ? approver.getApprovalOrder() : 1;
            if (stage.getExecutionType() == WorkflowExecutionType.SEQUENTIAL && approverOrder != targetOrder) {
                continue; // Sequential will assign remaining when current order completes
            }

            WorkflowTask task = WorkflowTask.builder()
                    .workflowTransaction(transaction)
                    .workflowStage(stage)
                    .assignedUserId(approver.getUserId())
                    .assignedRoleName(approver.getRoleName())
                    .taskStatus(WorkflowTaskStatus.PENDING)
                    .assignedAt(now)
                    .dueAt(dueDate)
                    .version(0L)
                    .build();

            task = taskRepository.save(task);

            // Send notification
            if (approver.getUserId() != null) {
                notificationService.sendNotification(
                        transaction.getCompanyId(),
                        transaction,
                        task,
                        approver.getUserId(),
                        WorkflowNotificationType.TASK_ASSIGNED,
                        "Workflow Approval Required",
                        "New approval task assigned for " + transaction.getDocumentType() + " #"
                                + transaction.getDocumentNumber(),
                        WorkflowChannel.IN_APP);
            }
        }
    }

    private void assertCanActionTask(WorkflowTask task, WorkflowTransaction txn, UUID userId, UUID callerCompanyId) {
        boolean isSystemAdmin = SecurityUtils.isSystemAdmin();

        // 1. Cross-company tenant isolation check
        UUID effectiveCompanyId = callerCompanyId != null ? callerCompanyId
                : SecurityUtils.getCurrentCompanyId().orElse(null);
        if (!isSystemAdmin && effectiveCompanyId != null && txn != null && txn.getCompanyId() != null) {
            if (!txn.getCompanyId().equals(effectiveCompanyId)) {
                log.warn(
                        "Cross-company access violation: user {} in company {} attempted to action task {} belonging to company {}",
                        userId, effectiveCompanyId, task.getId(), txn.getCompanyId());
                throw new UnauthorizedWorkflowActionException(
                        "Cross-company access denied: task does not belong to the selected company.");
            }
        }

        // 2. Assignment / authorization check (if assigned to specific user or role)
        boolean hasSecurityContext = SecurityUtils.getAuthenticatedUser().isPresent()
                || SecurityUtils.getCurrentUser().isPresent()
                || CurrentUserContext.isAuthenticated();
        boolean isParentOverride = SecurityUtils.isParentAuthorityRole();

        if (!isSystemAdmin && !isParentOverride && hasSecurityContext) {
            if (task.getAssignedUserId() != null || task.getAssignedRoleName() != null) {
                boolean userMatched = task.getAssignedUserId() != null && task.getAssignedUserId().equals(userId);
                boolean roleMatched = task.getAssignedRoleName() != null
                        && SecurityUtils.hasAuthorityForRole(SecurityUtils.getCurrentRoles(), task.getAssignedRoleName());
                if (!userMatched && !roleMatched) {
                    log.warn("Unauthorized task action attempt: user {} does not have role {} or match assignee {}",
                            userId, task.getAssignedRoleName(), task.getAssignedUserId());
                    throw new UnauthorizedWorkflowActionException("You are not authorized to action this workflow task.");
                }
            } else {
                log.warn("Unassigned task action attempt by non-admin user {}", userId);
                throw new UnauthorizedWorkflowActionException("You are not authorized to action unassigned workflow tasks.");
            }
        } else if (isParentOverride && task.getAssignedRoleName() != null
                && !SecurityUtils.hasRole(task.getAssignedRoleName())) {
            log.info("Parent authority override: user {} ({}) actioning task {} assigned to role {}",
                    userId, SecurityUtils.resolveActingAuthorityRole(SecurityUtils.getCurrentRoles()).orElse("ADMIN"),
                    task.getId(), task.getAssignedRoleName());
        }
    }

    private List<String> resolveCreatorRoles(SubmitWorkflowRequest request) {
        List<String> roles = new ArrayList<>();
        if (request.getMetadata() != null) {
            Object rawRoles = request.getMetadata().get("createdByRoles");
            if (rawRoles instanceof Collection<?> col) {
                for (Object item : col) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        roles.add(String.valueOf(item).trim());
                    }
                }
            }
            for (String key : List.of("createdByRole", "initiatedByRole", "creatorRole", "userRole")) {
                Object val = request.getMetadata().get(key);
                if (val != null && !String.valueOf(val).isBlank()) {
                    roles.add(String.valueOf(val).trim());
                }
            }
        }
        if (roles.isEmpty()) {
            UUID currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            if (request.getInitiatedBy() == null || request.getInitiatedBy().equals(currentUserId)) {
                List<String> currentRoles = SecurityUtils.getCurrentRoles();
                if (currentRoles != null) {
                    roles.addAll(currentRoles);
                }
            }
        }
        return roles;
    }

    private String resolveTargetApproverRole(SubmitWorkflowRequest request, WorkflowStage firstStage) {
        if (request.getMetadata() != null) {
            Object metaRole = request.getMetadata().get("approverRole");
            if (metaRole != null && !String.valueOf(metaRole).isBlank()) {
                return String.valueOf(metaRole).trim();
            }
        }
        if (firstStage != null && firstStage.getId() != null) {
            List<WorkflowApprover> approvers = approverRepository
                    .findByWorkflowStageIdAndIsDeletedFalseOrderByApprovalOrderAsc(firstStage.getId());
            for (WorkflowApprover approver : approvers) {
                if (StringUtils.hasText(approver.getRoleName())) {
                    return approver.getRoleName().trim();
                }
            }
        }
        return null;
    }

    private boolean isActingViaParentOverride(WorkflowTask task, UUID userId) {
        if (SecurityUtils.isSystemAdmin()) {
            return false;
        }
        boolean userMatched = task.getAssignedUserId() != null && task.getAssignedUserId().equals(userId);
        boolean directRoleMatched = task.getAssignedRoleName() != null && SecurityUtils.hasRole(task.getAssignedRoleName());
        if (userMatched || directRoleMatched) {
            return false;
        }
        return SecurityUtils.isParentAuthorityRole()
                || (task.getAssignedRoleName() != null
                        && SecurityUtils.hasAuthorityForRole(SecurityUtils.getCurrentRoles(), task.getAssignedRoleName()));
    }

    private String formatCommentsWithOverride(WorkflowTask task, UUID userId, String actionVerb, String baseComments) {
        if (!isActingViaParentOverride(task, userId)) {
            return baseComments;
        }
        String parentRole = SecurityUtils.resolveActingAuthorityRole(SecurityUtils.getCurrentRoles()).orElse("OWNER");
        String targetRole = StringUtils.hasText(task.getAssignedRoleName()) ? task.getAssignedRoleName() : "UNASSIGNED";
        String tag = "[" + actionVerb + " by " + parentRole + " (Override) on behalf of " + targetRole + "]";
        return StringUtils.hasText(baseComments) ? baseComments.trim() + " " + tag : tag;
    }

    private String buildOverrideMetadataJson(WorkflowTask task, UUID userId) {
        if (!isActingViaParentOverride(task, userId)) {
            return null;
        }
        String parentRole = SecurityUtils.resolveActingAuthorityRole(SecurityUtils.getCurrentRoles()).orElse("OWNER");
        String targetRole = StringUtils.hasText(task.getAssignedRoleName()) ? task.getAssignedRoleName() : "UNASSIGNED";
        return String.format(
                "{\"approvedByRole\":\"%s (Override)\",\"actingRole\":\"%s\",\"onBehalfOfRole\":\"%s\",\"override\":true}",
                parentRole, parentRole, targetRole.replace("\"", ""));
    }

    @Override
    @Transactional
    public WorkflowTaskResponse approveTask(UUID taskId, ApproveTaskRequest request, UUID userId, String userName) {
        return approveTask(taskId, request, userId, userName, null);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse approveTask(UUID taskId, ApproveTaskRequest request, UUID userId, String userName,
            UUID companyId) {
        WorkflowTask task = taskRepository.findByIdAndIsDeletedFalse(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTask", "id", taskId));

        if (task.getTaskStatus() != WorkflowTaskStatus.PENDING) {
            throw new WorkflowValidationException(
                    "Task is not in PENDING status. Current status: " + task.getTaskStatus());
        }

        // Concurrency check
        if (request.getVersion() != null && !task.getVersion().equals(request.getVersion())) {
            throw new ConcurrentWorkflowModificationException("Task was modified by another transaction.");
        }

        LocalDateTime now = LocalDateTime.now();
        WorkflowTransaction txn = task.getWorkflowTransaction();
        WorkflowStage stage = task.getWorkflowStage();

        // Enforce separation of duties: document initiator cannot approve their own
        // workflow task
        if (txn != null && txn.getInitiatedBy() != null && txn.getInitiatedBy().equals(userId)) {
            log.warn(
                    "Separation of duties violation: user {} attempted to approve workflow transaction {} initiated by them",
                    userId, txn.getId());
            throw new UnauthorizedWorkflowActionException(
                    "Document initiator cannot approve their own workflow task (separation of duties).");
        }

        assertCanActionTask(task, txn, userId, companyId);

        String effectiveComments = formatCommentsWithOverride(task, userId, "Approved", request.getComments());
        String overrideMetadata = buildOverrideMetadataJson(task, userId);

        // Mark task approved
        task.setTaskStatus(WorkflowTaskStatus.APPROVED);
        task.setActionTaken("APPROVE");
        task.setCompletedAt(now);
        task.setCompletedBy(userId);
        task.setCompletedByName(userName);
        task.setComments(effectiveComments);
        task.setVersion(task.getVersion() + 1);
        taskRepository.save(task);

        // Record action audit log
        WorkflowAction action = WorkflowAction.builder()
                .workflowTransaction(txn)
                .workflowTask(task)
                .actionType(WorkflowActionType.APPROVE)
                .performedBy(userId)
                .performedByName(userName)
                .previousStatus("PENDING")
                .newStatus("APPROVED")
                .comments(effectiveComments)
                .metadata(overrideMetadata)
                .createdAt(now)
                .build();
        actionRepository.save(action);

        // Add comment if provided
        if (StringUtils.hasText(request.getComments())) {
            WorkflowComment comment = WorkflowComment.builder()
                    .workflowTransaction(txn)
                    .workflowTask(task)
                    .userId(userId)
                    .userName(userName)
                    .commentText(request.getComments())
                    .isInternal(false)
                    .createdAt(now)
                    .build();
            commentRepository.save(comment);
        }

        // Check if stage is complete
        boolean stageCompleted = checkStageCompletion(txn, stage);

        if (stageCompleted) {
            advanceWorkflow(txn, stage, userId, userName);
        }

        return mapToTaskResponse(task);
    }

    private boolean checkStageCompletion(WorkflowTransaction txn, WorkflowStage stage) {
        List<WorkflowTask> stageTasks = taskRepository
                .findByWorkflowTransactionIdAndWorkflowStageIdAndTaskStatusAndIsDeletedFalse(
                        txn.getId(), stage.getId(), WorkflowTaskStatus.APPROVED);

        int approvalsCount = stageTasks.size();

        if (stage.getExecutionType() == WorkflowExecutionType.PARALLEL) {
            return approvalsCount >= stage.getMinimumApprovalsRequired();
        } else {
            // SEQUENTIAL: check if there are higher order approvers
            List<WorkflowApprover> allApprovers = approverRepository
                    .findByWorkflowStageIdAndIsDeletedFalseOrderByApprovalOrderAsc(stage.getId());

            long pendingCount = taskRepository
                    .countByWorkflowTransactionIdAndWorkflowStageIdAndTaskStatusAndIsDeletedFalse(
                            txn.getId(), stage.getId(), WorkflowTaskStatus.PENDING);

            if (pendingCount > 0) {
                return false;
            }

            // Find next approval order
            Set<UUID> completedUserIds = stageTasks.stream().map(WorkflowTask::getCompletedBy).filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Optional<WorkflowApprover> nextApprover = allApprovers.stream()
                    .filter(a -> a.getUserId() != null && !completedUserIds.contains(a.getUserId()))
                    .findFirst();

            if (nextApprover.isPresent()) {
                // Assign task to next sequential approver
                WorkflowApprover app = nextApprover.get();
                WorkflowTask nextTask = WorkflowTask.builder()
                        .workflowTransaction(txn)
                        .workflowStage(stage)
                        .assignedUserId(app.getUserId())
                        .assignedRoleName(app.getRoleName())
                        .taskStatus(WorkflowTaskStatus.PENDING)
                        .assignedAt(LocalDateTime.now())
                        .dueAt(slaService.calculateTaskDueDate(stage))
                        .version(0L)
                        .build();
                taskRepository.save(nextTask);

                if (app.getUserId() != null) {
                    notificationService.sendNotification(
                            txn.getCompanyId(),
                            txn,
                            nextTask,
                            app.getUserId(),
                            WorkflowNotificationType.TASK_ASSIGNED,
                            "Workflow Approval Required",
                            "New approval task assigned for " + txn.getDocumentType() + " #" + txn.getDocumentNumber(),
                            WorkflowChannel.IN_APP);
                }
                return false;
            }

            return approvalsCount >= stage.getMinimumApprovalsRequired();
        }
    }

    private void advanceWorkflow(WorkflowTransaction txn, WorkflowStage currentStage, UUID userId, String userName) {
        // Find next stage in sequence
        Optional<WorkflowStage> nextStageOpt = stageRepository.findNextStage(
                txn.getWorkflowDefinition().getId(), currentStage.getSequenceNo());

        if (nextStageOpt.isPresent()) {
            WorkflowStage nextStage = nextStageOpt.get();
            txn.setCurrentStage(nextStage);
            txn.setVersion(txn.getVersion() + 1);
            transactionRepository.save(txn);

            // Assign tasks for next stage
            assignTasksForStage(txn, nextStage);

            // Outbound callback for stage change
            callbackService.triggerCallback(txn, "WORKFLOW_STAGE_CHANGED",
                    "Advanced to stage " + nextStage.getStageName(), userId, userName);
        } else {
            // All stages complete -> WORKFLOW APPROVED
            txn.setStatus("APPROVED");
            txn.setCompletedAt(LocalDateTime.now());
            txn.setVersion(txn.getVersion() + 1);
            transactionRepository.save(txn);

            // Audit
            WorkflowAction completeAction = WorkflowAction.builder()
                    .workflowTransaction(txn)
                    .actionType(WorkflowActionType.COMPLETE)
                    .performedBy(userId)
                    .performedByName(userName)
                    .previousStatus("PENDING")
                    .newStatus("APPROVED")
                    .comments("Workflow successfully completed and approved.")
                    .createdAt(LocalDateTime.now())
                    .build();
            actionRepository.save(completeAction);

            // Outbound callback to business service (Account, Inventory, CRM, etc.)
            callbackService.triggerCallback(txn, "WORKFLOW_APPROVED", "Workflow fully approved", userId, userName);
            publishPostApprovalAutomationEvent(txn, "workflow.document.approved", "APPROVED", "Workflow fully approved", userId, userName);

            // Notify initiator
            notificationService.sendNotification(
                    txn.getCompanyId(),
                    txn,
                    null,
                    txn.getInitiatedBy(),
                    WorkflowNotificationType.WORKFLOW_APPROVED,
                    "Workflow Approved",
                    "Your workflow for " + txn.getDocumentType() + " #" + txn.getDocumentNumber()
                            + " has been approved.",
                    WorkflowChannel.IN_APP);
        }
    }

    @Override
    @Transactional
    public WorkflowTaskResponse rejectTask(UUID taskId, RejectTaskRequest request, UUID userId, String userName) {
        return rejectTask(taskId, request, userId, userName, null);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse rejectTask(UUID taskId, RejectTaskRequest request, UUID userId, String userName,
            UUID companyId) {
        WorkflowTask task = taskRepository.findByIdAndIsDeletedFalse(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTask", "id", taskId));

        if (task.getTaskStatus() != WorkflowTaskStatus.PENDING) {
            throw new WorkflowValidationException("Task is not PENDING. Current status: " + task.getTaskStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        WorkflowTransaction txn = task.getWorkflowTransaction();
        WorkflowStage stage = task.getWorkflowStage();

        assertCanActionTask(task, txn, userId, companyId);

        String effectiveComments = formatCommentsWithOverride(task, userId, "Rejected", request.getComments());
        String overrideMetadata = buildOverrideMetadataJson(task, userId);

        task.setTaskStatus(WorkflowTaskStatus.REJECTED);
        task.setActionTaken("REJECT");
        task.setCompletedAt(now);
        task.setCompletedBy(userId);
        task.setCompletedByName(userName);
        task.setComments(effectiveComments);
        task.setVersion(task.getVersion() + 1);
        taskRepository.save(task);

        // Record action audit log
        WorkflowAction action = WorkflowAction.builder()
                .workflowTransaction(txn)
                .workflowTask(task)
                .actionType(WorkflowActionType.REJECT)
                .performedBy(userId)
                .performedByName(userName)
                .previousStatus("PENDING")
                .newStatus("REJECTED")
                .comments(effectiveComments)
                .metadata(overrideMetadata)
                .createdAt(now)
                .build();
        actionRepository.save(action);

        if (stage.getRejectionAction() == WorkflowRejectionAction.RETURN_TO_INITIATOR) {
            txn.setStatus("RETURNED");
            txn.setVersion(txn.getVersion() + 1);
            transactionRepository.save(txn);

            callbackService.triggerCallback(txn, "WORKFLOW_RETURNED", request.getComments(), userId, userName);

            notificationService.sendNotification(
                    txn.getCompanyId(),
                    txn,
                    task,
                    txn.getInitiatedBy(),
                    WorkflowNotificationType.WORKFLOW_RETURNED,
                    "Workflow Returned",
                    "Document " + txn.getDocumentNumber() + " was returned: " + request.getComments(),
                    WorkflowChannel.IN_APP);
        } else {
            // REJECT_DOCUMENT: mark entire workflow REJECTED
            txn.setStatus("REJECTED");
            txn.setCompletedAt(now);
            txn.setVersion(txn.getVersion() + 1);
            transactionRepository.save(txn);

            // Cancel any remaining pending tasks
            List<WorkflowTask> pending = taskRepository
                    .findByWorkflowTransactionIdAndIsDeletedFalseOrderByAssignedAtAsc(txn.getId());
            for (WorkflowTask pt : pending) {
                if (pt.getTaskStatus() == WorkflowTaskStatus.PENDING) {
                    pt.setTaskStatus(WorkflowTaskStatus.CANCELLED);
                    taskRepository.save(pt);
                }
            }

            callbackService.triggerCallback(txn, "WORKFLOW_REJECTED", request.getComments(), userId, userName);
            publishPostApprovalAutomationEvent(txn, "workflow.document.rejected", "REJECTED", request.getComments(), userId, userName);

            notificationService.sendNotification(
                    txn.getCompanyId(),
                    txn,
                    task,
                    txn.getInitiatedBy(),
                    WorkflowNotificationType.WORKFLOW_REJECTED,
                    "Workflow Rejected",
                    "Document " + txn.getDocumentNumber() + " was rejected: " + request.getComments(),
                    WorkflowChannel.IN_APP);
        }

        return mapToTaskResponse(task);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse returnTask(UUID taskId, ReturnTaskRequest request, UUID userId, String userName) {
        return returnTask(taskId, request, userId, userName, null);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse returnTask(UUID taskId, ReturnTaskRequest request, UUID userId, String userName,
            UUID companyId) {
        WorkflowTask task = taskRepository.findByIdAndIsDeletedFalse(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTask", "id", taskId));

        WorkflowTransaction txn = task.getWorkflowTransaction();
        assertCanActionTask(task, txn, userId, companyId);
        LocalDateTime now = LocalDateTime.now();

        task.setTaskStatus(WorkflowTaskStatus.REJECTED);
        task.setActionTaken("RETURN");
        task.setCompletedAt(now);
        task.setCompletedBy(userId);
        task.setCompletedByName(userName);
        task.setComments(request.getComments());
        taskRepository.save(task);

        txn.setStatus("RETURNED");
        transactionRepository.save(txn);

        WorkflowAction action = WorkflowAction.builder()
                .workflowTransaction(txn)
                .workflowTask(task)
                .actionType(WorkflowActionType.RETURN)
                .performedBy(userId)
                .performedByName(userName)
                .previousStatus("PENDING")
                .newStatus("RETURNED")
                .comments(request.getComments())
                .createdAt(now)
                .build();
        actionRepository.save(action);

        callbackService.triggerCallback(txn, "WORKFLOW_RETURNED", request.getComments(), userId, userName);

        notificationService.sendNotification(
                txn.getCompanyId(),
                txn,
                task,
                txn.getInitiatedBy(),
                WorkflowNotificationType.WORKFLOW_RETURNED,
                "Workflow Returned",
                "Workflow returned to initiator: " + request.getComments(),
                WorkflowChannel.IN_APP);

        return mapToTaskResponse(task);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse delegateTask(UUID taskId, DelegateTaskRequest request, UUID userId, String userName) {
        return delegateTask(taskId, request, userId, userName, null);
    }

    @Override
    @Transactional
    public WorkflowTaskResponse delegateTask(UUID taskId, DelegateTaskRequest request, UUID userId, String userName,
            UUID companyId) {
        WorkflowTask task = taskRepository.findByIdAndIsDeletedFalse(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTask", "id", taskId));

        WorkflowTransaction txn = task.getWorkflowTransaction();
        assertCanActionTask(task, txn, userId, companyId);

        task.setDelegatedFromUserId(userId);
        task.setAssignedUserId(request.getTargetUserId());
        task.setComments(
                "Delegated by " + userName + (request.getComments() != null ? ": " + request.getComments() : ""));
        taskRepository.save(task);

        WorkflowAction action = WorkflowAction.builder()
                .workflowTransaction(task.getWorkflowTransaction())
                .workflowTask(task)
                .actionType(WorkflowActionType.DELEGATE)
                .performedBy(userId)
                .performedByName(userName)
                .previousStatus("PENDING")
                .newStatus("DELEGATED")
                .comments(request.getComments())
                .createdAt(LocalDateTime.now())
                .build();
        actionRepository.save(action);

        notificationService.sendNotification(
                task.getWorkflowTransaction().getCompanyId(),
                task.getWorkflowTransaction(),
                task,
                request.getTargetUserId(),
                WorkflowNotificationType.TASK_ASSIGNED,
                "Workflow Task Delegated To You",
                "Approval task for " + task.getWorkflowTransaction().getDocumentNumber() + " was delegated to you by "
                        + userName,
                WorkflowChannel.IN_APP);

        return mapToTaskResponse(task);
    }

    @Override
    @Transactional
    public WorkflowTransactionResponse cancelWorkflow(UUID transactionId, CancelWorkflowRequest request, UUID userId,
            String userName) {
        WorkflowTransaction txn = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTransaction", "id", transactionId));

        if (!"PENDING".equals(txn.getStatus()) && !"RETURNED".equals(txn.getStatus())) {
            throw new WorkflowValidationException("Cannot cancel workflow in status: " + txn.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        txn.setStatus("CANCELLED");
        txn.setCancelledAt(now);
        txn.setVersion(txn.getVersion() + 1);
        transactionRepository.save(txn);

        // Cancel all pending tasks
        List<WorkflowTask> tasks = taskRepository
                .findByWorkflowTransactionIdAndIsDeletedFalseOrderByAssignedAtAsc(txn.getId());
        for (WorkflowTask t : tasks) {
            if (t.getTaskStatus() == WorkflowTaskStatus.PENDING) {
                t.setTaskStatus(WorkflowTaskStatus.CANCELLED);
                taskRepository.save(t);
            }
        }

        WorkflowAction action = WorkflowAction.builder()
                .workflowTransaction(txn)
                .actionType(WorkflowActionType.CANCEL)
                .performedBy(userId)
                .performedByName(userName)
                .previousStatus("PENDING")
                .newStatus("CANCELLED")
                .comments(request.getReason())
                .createdAt(now)
                .build();
        actionRepository.save(action);

        callbackService.triggerCallback(txn, "WORKFLOW_CANCELLED", request.getReason(), userId, userName);

        return mapToTransactionResponse(txn);
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowTransactionResponse getTransaction(UUID transactionId, UUID companyId) {
        WorkflowTransaction txn = transactionRepository.findByIdAndCompanyIdAndIsDeletedFalse(transactionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTransaction", "id", transactionId));
        return mapToTransactionResponse(txn);
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowTransactionResponse getTransactionByDocument(UUID companyId, String documentType, UUID documentId) {
        WorkflowTransaction txn = transactionRepository.findByCompanyIdAndDocumentTypeAndDocumentIdAndIsDeletedFalse(
                companyId, documentType, documentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "WorkflowTransaction for document " + documentType + " (" + documentId + ")"));
        return mapToTransactionResponse(txn);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WorkflowTransactionResponse> searchTransactions(UUID companyId, String moduleName, String documentType,
            String status, Pageable pageable) {
        return transactionRepository.searchTransactions(companyId, moduleName, documentType, status, pageable)
                .map(this::mapToTransactionResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WorkflowTaskResponse> getUserTasks(UUID userId, List<String> roles, WorkflowTaskStatus status,
            Pageable pageable) {
        return getUserTasks(userId, roles, status, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WorkflowTaskResponse> getUserTasks(UUID userId, List<String> roles, WorkflowTaskStatus status,
            UUID companyId, Pageable pageable) {
        WorkflowTaskStatus targetStatus = status != null ? status : WorkflowTaskStatus.PENDING;
        boolean hasUniversalTenantAuthority = SecurityUtils.isParentAuthorityRole(roles)
                || (roles != null && roles.stream().anyMatch(r -> "SYSTEM_ADMIN".equalsIgnoreCase(r)
                        || "ROLE_SYSTEM_ADMIN".equalsIgnoreCase(r) || "SCOPE_SYSTEM_ADMIN".equalsIgnoreCase(r)));
        List<String> effectiveRoles = new ArrayList<>(SecurityUtils.getEffectiveSubordinateRoles(roles));
        Page<WorkflowTask> page;
        if (companyId != null) {
            if (hasUniversalTenantAuthority) {
                page = taskRepository.findAllTasksByCompany(companyId, targetStatus, pageable);
            } else {
                page = !effectiveRoles.isEmpty()
                        ? taskRepository.findUserTasksByCompany(companyId, userId, effectiveRoles, targetStatus, pageable)
                        : taskRepository.findByCompanyIdAndAssignedUserIdAndTaskStatusAndIsDeletedFalse(companyId, userId,
                                targetStatus, pageable);
            }
        } else {
            if (hasUniversalTenantAuthority) {
                page = taskRepository.findAllTasksByStatus(targetStatus, pageable);
            } else {
                page = !effectiveRoles.isEmpty()
                        ? taskRepository.findUserTasks(userId, effectiveRoles, targetStatus, pageable)
                        : taskRepository.findByAssignedUserIdAndTaskStatusAndIsDeletedFalse(userId, targetStatus, pageable);
            }
        }

        return page.map(this::mapToTaskResponse);
    }

    @Override
    @Transactional
    public WorkflowCommentResponse addComment(UUID transactionId, AddCommentRequest request, UUID userId,
            String userName) {
        WorkflowTransaction txn = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowTransaction", "id", transactionId));

        WorkflowTask task = null;
        if (request.getTaskId() != null) {
            task = taskRepository.findById(request.getTaskId()).orElse(null);
        }

        WorkflowComment comment = WorkflowComment.builder()
                .workflowTransaction(txn)
                .workflowTask(task)
                .userId(userId)
                .userName(userName)
                .commentText(request.getCommentText())
                .isInternal(request.getIsInternal() != null ? request.getIsInternal() : false)
                .createdAt(LocalDateTime.now())
                .build();

        comment = commentRepository.save(comment);

        return WorkflowCommentResponse.builder()
                .id(comment.getId())
                .workflowTransactionId(txn.getId())
                .workflowTaskId(task != null ? task.getId() : null)
                .userId(comment.getUserId())
                .userName(comment.getUserName())
                .commentText(comment.getCommentText())
                .isInternal(comment.getIsInternal())
                .createdAt(comment.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkflowCommentResponse> getComments(UUID transactionId) {
        return commentRepository.findByWorkflowTransactionIdAndIsDeletedFalseOrderByCreatedAtAsc(transactionId)
                .stream().map(c -> WorkflowCommentResponse.builder()
                        .id(c.getId())
                        .workflowTransactionId(c.getWorkflowTransaction().getId())
                        .workflowTaskId(c.getWorkflowTask() != null ? c.getWorkflowTask().getId() : null)
                        .userId(c.getUserId())
                        .userName(c.getUserName())
                        .commentText(c.getCommentText())
                        .isInternal(c.getIsInternal())
                        .createdAt(c.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkflowActionResponse> getAuditHistory(UUID transactionId) {
        return actionRepository.findByWorkflowTransactionIdOrderByCreatedAtAsc(transactionId)
                .stream().map(a -> WorkflowActionResponse.builder()
                        .id(a.getId())
                        .workflowTransactionId(a.getWorkflowTransaction().getId())
                        .workflowTaskId(a.getWorkflowTask() != null ? a.getWorkflowTask().getId() : null)
                        .actionType(a.getActionType())
                        .performedBy(a.getPerformedBy())
                        .performedByName(a.getPerformedByName())
                        .previousStatus(a.getPreviousStatus())
                        .newStatus(a.getNewStatus())
                        .comments(a.getComments())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private WorkflowTransactionResponse mapToTransactionResponse(WorkflowTransaction txn) {
        List<WorkflowTask> tasks = taskRepository
                .findByWorkflowTransactionIdAndIsDeletedFalseOrderByAssignedAtAsc(txn.getId());
        List<WorkflowAction> actions = actionRepository.findByWorkflowTransactionIdOrderByCreatedAtAsc(txn.getId());

        return WorkflowTransactionResponse.builder()
                .id(txn.getId())
                .companyId(txn.getCompanyId())
                .workflowDefinitionId(txn.getWorkflowDefinition() != null ? txn.getWorkflowDefinition().getId() : null)
                .workflowDefinitionName(
                        txn.getWorkflowDefinition() != null ? txn.getWorkflowDefinition().getWorkflowName() : null)
                .moduleName(txn.getModuleName())
                .entityType(txn.getEntityType())
                .entityId(txn.getEntityId())
                .documentType(txn.getDocumentType())
                .documentId(txn.getDocumentId())
                .documentNumber(txn.getDocumentNumber())
                .callbackUrl(txn.getCallbackUrl())
                .currentStageId(txn.getCurrentStage() != null ? txn.getCurrentStage().getId() : null)
                .currentStageName(txn.getCurrentStage() != null ? txn.getCurrentStage().getStageName() : null)
                .currentStageSequence(txn.getCurrentStage() != null ? txn.getCurrentStage().getSequenceNo() : null)
                .status(txn.getStatus())
                .initiatedBy(txn.getInitiatedBy())
                .initiatedByName(txn.getInitiatedByName())
                .initiatedAt(txn.getInitiatedAt())
                .submittedAt(txn.getSubmittedAt())
                .completedAt(txn.getCompletedAt())
                .cancelledAt(txn.getCancelledAt())
                .version(txn.getVersion())
                .createdAt(txn.getCreatedAt())
                .tasks(tasks.stream().map(this::mapToTaskResponse).collect(Collectors.toList()))
                .actions(actions.stream().map(a -> WorkflowActionResponse.builder()
                        .id(a.getId())
                        .workflowTransactionId(txn.getId())
                        .workflowTaskId(a.getWorkflowTask() != null ? a.getWorkflowTask().getId() : null)
                        .actionType(a.getActionType())
                        .performedBy(a.getPerformedBy())
                        .performedByName(a.getPerformedByName())
                        .previousStatus(a.getPreviousStatus())
                        .newStatus(a.getNewStatus())
                        .comments(a.getComments())
                        .createdAt(a.getCreatedAt())
                        .build()).collect(Collectors.toList()))
                .build();
    }

    private WorkflowTaskResponse mapToTaskResponse(WorkflowTask task) {
        return WorkflowTaskResponse.builder()
                .id(task.getId())
                .workflowTransactionId(
                        task.getWorkflowTransaction() != null ? task.getWorkflowTransaction().getId() : null)
                .documentType(
                        task.getWorkflowTransaction() != null ? task.getWorkflowTransaction().getDocumentType() : null)
                .documentNumber(
                        task.getWorkflowTransaction() != null ? task.getWorkflowTransaction().getDocumentNumber()
                                : null)
                .workflowStageId(task.getWorkflowStage() != null ? task.getWorkflowStage().getId() : null)
                .stageName(task.getWorkflowStage() != null ? task.getWorkflowStage().getStageName() : null)
                .stageSequence(task.getWorkflowStage() != null ? task.getWorkflowStage().getSequenceNo() : null)
                .assignedUserId(task.getAssignedUserId())
                .assignedRoleName(task.getAssignedRoleName())
                .delegatedFromUserId(task.getDelegatedFromUserId())
                .taskStatus(task.getTaskStatus())
                .actionTaken(task.getActionTaken())
                .assignedAt(task.getAssignedAt())
                .dueAt(task.getDueAt())
                .completedAt(task.getCompletedAt())
                .completedBy(task.getCompletedBy())
                .completedByName(task.getCompletedByName())
                .comments(task.getComments())
                .version(task.getVersion())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowUiDetailsResponse getUiDetails(UUID transactionId, UUID companyId, UUID currentUserId,
            List<String> roles) {
        WorkflowTransaction txn = (companyId != null)
                ? transactionRepository.findByIdAndCompanyIdAndIsDeletedFalse(transactionId, companyId)
                        .orElseThrow(() -> new ResourceNotFoundException("WorkflowTransaction", "id", transactionId))
                : transactionRepository.findById(transactionId)
                        .orElseThrow(() -> new ResourceNotFoundException("WorkflowTransaction", "id", transactionId));
        return buildUiDetails(txn, currentUserId, roles);
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowUiDetailsResponse getUiDetailsByDocument(UUID companyId, String documentType, UUID documentId,
            UUID currentUserId, List<String> roles) {
        Optional<WorkflowTransaction> txnOpt = transactionRepository
                .findByCompanyIdAndDocumentTypeAndDocumentIdAndIsDeletedFalse(
                        companyId, documentType, documentId);

        if (txnOpt.isEmpty()) {
            WorkflowPermittedActions permittedActions = WorkflowPermittedActions.builder()
                    .canSubmit(true)
                    .availableActions(List.of("SUBMIT"))
                    .build();

            return WorkflowUiDetailsResponse.builder()
                    .permittedActions(permittedActions)
                    .tasks(Collections.emptyList())
                    .comments(Collections.emptyList())
                    .attachments(Collections.emptyList())
                    .availableTransitions(Collections.emptyList())
                    .auditTrail(Collections.emptyList())
                    .build();
        }

        return buildUiDetails(txnOpt.get(), currentUserId, roles);
    }

    private WorkflowUiDetailsResponse buildUiDetails(WorkflowTransaction txn, UUID currentUserId, List<String> roles) {
        WorkflowTransactionResponse txnResponse = mapToTransactionResponse(txn);

        WorkflowDefinitionResponse defResponse = null;
        if (txn.getWorkflowDefinition() != null) {
            try {
                defResponse = definitionService.getDefinition(txn.getWorkflowDefinition().getId(), txn.getCompanyId());
            } catch (Exception ex) {
                log.warn("Could not fetch full definition for transaction {}: {}", txn.getId(), ex.getMessage());
            }
        }

        // Current Stage
        WorkflowDefinitionResponse.StageResponse currentStageResponse = null;
        if (defResponse != null && defResponse.getStages() != null && txn.getCurrentStage() != null) {
            currentStageResponse = defResponse.getStages().stream()
                    .filter(s -> s.getId().equals(txn.getCurrentStage().getId()))
                    .findFirst()
                    .orElse(null);
        }

        // Available transitions
        List<WorkflowDefinitionResponse.TransitionResponse> availableTransitions = Collections.emptyList();
        if (defResponse != null && defResponse.getTransitions() != null && txn.getCurrentStage() != null) {
            UUID currentStageId = txn.getCurrentStage().getId();
            availableTransitions = defResponse.getTransitions().stream()
                    .filter(t -> t.getSourceStageId() == null || currentStageId.equals(t.getSourceStageId()))
                    .collect(Collectors.toList());
        }

        // Tasks
        List<WorkflowTask> taskEntities = taskRepository
                .findByWorkflowTransactionIdAndIsDeletedFalseOrderByAssignedAtAsc(txn.getId());
        List<WorkflowTaskResponse> taskResponses = taskEntities.stream()
                .map(this::mapToTaskResponse)
                .collect(Collectors.toList());

        // Find current pending task for current user
        Set<String> userRolesSet = (roles != null)
                ? roles.stream().map(r -> r.toUpperCase().replace("ROLE_", "")).collect(Collectors.toSet())
                : Collections.emptySet();

        boolean isSystemAdmin = (roles != null && roles.stream().anyMatch(r -> "SYSTEM_ADMIN".equalsIgnoreCase(r)
                || "ROLE_SYSTEM_ADMIN".equalsIgnoreCase(r) || "SCOPE_SYSTEM_ADMIN".equalsIgnoreCase(r)));
        boolean isParentAuthority = SecurityUtils.isParentAuthorityRole(roles);

        WorkflowTask userPendingTask = null;
        for (WorkflowTask t : taskEntities) {
            if (t.getTaskStatus() == WorkflowTaskStatus.PENDING) {
                boolean matchUser = currentUserId != null && currentUserId.equals(t.getAssignedUserId());
                boolean matchRole = t.getAssignedRoleName() != null &&
                        (userRolesSet.contains(t.getAssignedRoleName().toUpperCase().replace("ROLE_", ""))
                                || SecurityUtils.hasAuthorityForRole(roles, t.getAssignedRoleName()));
                if (matchUser || matchRole) {
                    userPendingTask = t;
                    break;
                }
            }
        }

        if (userPendingTask == null && (isSystemAdmin || isParentAuthority)) {
            userPendingTask = taskEntities.stream()
                    .filter(t -> t.getTaskStatus() == WorkflowTaskStatus.PENDING)
                    .findFirst()
                    .orElse(null);
        }

        WorkflowTaskResponse currentTaskResponse = userPendingTask != null ? mapToTaskResponse(userPendingTask) : null;

        // Permitted Actions
        boolean isInitiator = currentUserId != null && currentUserId.equals(txn.getInitiatedBy());
        boolean isApprover = currentTaskResponse != null;
        boolean isPending = "PENDING".equalsIgnoreCase(txn.getStatus());
        boolean isReturned = "RETURNED".equalsIgnoreCase(txn.getStatus());
        boolean isDraft = "DRAFT".equalsIgnoreCase(txn.getStatus());
        boolean isTerminal = "COMPLETED".equalsIgnoreCase(txn.getStatus()) ||
                "REJECTED".equalsIgnoreCase(txn.getStatus()) ||
                "CANCELLED".equalsIgnoreCase(txn.getStatus());

        boolean canSubmit = (isDraft || isReturned) && (isInitiator || isSystemAdmin);
        boolean canApprove = isPending && (isApprover || isSystemAdmin);
        boolean canReject = isPending && (isApprover || isSystemAdmin);
        boolean canReturn = isPending && (isApprover || isSystemAdmin);
        boolean canDelegate = isPending && (isApprover || isSystemAdmin);
        boolean canCancel = (isPending || isReturned) && (isInitiator || isSystemAdmin);
        boolean canAddComment = !isTerminal;
        boolean canUploadAttachment = !isTerminal;

        List<String> actions = new ArrayList<>();
        if (canApprove)
            actions.add("APPROVE");
        if (canReject)
            actions.add("REJECT");
        if (canReturn)
            actions.add("RETURN");
        if (canDelegate)
            actions.add("DELEGATE");
        if (canCancel)
            actions.add("CANCEL");
        if (canSubmit)
            actions.add("SUBMIT");
        if (canAddComment)
            actions.add("ADD_COMMENT");
        if (canUploadAttachment)
            actions.add("UPLOAD_ATTACHMENT");

        WorkflowPermittedActions permittedActions = WorkflowPermittedActions.builder()
                .canSubmit(canSubmit)
                .canApprove(canApprove)
                .canReject(canReject)
                .canReturn(canReturn)
                .canDelegate(canDelegate)
                .canCancel(canCancel)
                .canAddComment(canAddComment)
                .canUploadAttachment(canUploadAttachment)
                .isApprover(isApprover)
                .isInitiator(isInitiator)
                .isSystemAdmin(isSystemAdmin)
                .availableActions(actions)
                .build();

        // Comments
        List<WorkflowCommentResponse> comments = getComments(txn.getId());

        // Attachments
        List<WorkflowAttachment> attachmentsList = attachmentRepository
                .findByWorkflowTransactionIdAndIsDeletedFalseOrderByCreatedAtAsc(txn.getId());
        List<WorkflowAttachmentResponse> attachmentResponses = attachmentsList.stream()
                .map(att -> WorkflowAttachmentResponse.builder()
                        .id(att.getId())
                        .workflowTransactionId(txn.getId())
                        .workflowTaskId(att.getWorkflowTask() != null ? att.getWorkflowTask().getId() : null)
                        .fileName(att.getFileName())
                        .fileUrl(att.getFileUrl())
                        .contentType(att.getContentType())
                        .fileSize(att.getFileSize())
                        .uploadedBy(att.getUploadedBy())
                        .uploadedByName(att.getUploadedByName())
                        .createdAt(att.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        // Audit Trail
        List<WorkflowActionResponse> auditTrail = getAuditHistory(txn.getId());

        // Form Schema
        WorkflowFormSchema formSchema = formSchemaService.getSchemaForDocumentType(txn.getDocumentType());
        formSchema = formSchemaService.populateSchemaWithTransaction(formSchema, txn, isApprover || !canSubmit);

        return WorkflowUiDetailsResponse.builder()
                .transaction(txnResponse)
                .definition(defResponse)
                .currentStage(currentStageResponse)
                .availableTransitions(availableTransitions)
                .permittedActions(permittedActions)
                .tasks(taskResponses)
                .currentTask(currentTaskResponse)
                .comments(comments)
                .attachments(attachmentResponses)
                .auditTrail(auditTrail)
                .formSchema(formSchema)
                .build();
    }

    public static boolean isModuleCompatible(String requestedModule, String definitionModule, String documentType) {
        return com.erp.workflow.registry.DocumentTypeRegistry.isCompatible(requestedModule, definitionModule,
                documentType);
    }

    private void publishPostApprovalAutomationEvent(WorkflowTransaction txn, String eventName, String status, String reason, UUID userId, String userName) {
        if (automationWorkflowService == null || txn == null || txn.getCompanyId() == null) {
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("transactionId", txn.getId() != null ? txn.getId().toString() : null);
            payload.put("companyId", txn.getCompanyId().toString());
            payload.put("documentType", txn.getDocumentType());
            payload.put("documentId", txn.getDocumentId() != null ? txn.getDocumentId().toString() : null);
            payload.put("documentNumber", txn.getDocumentNumber());
            payload.put("moduleName", txn.getModuleName());
            payload.put("status", status);
            payload.put("reason", reason);
            payload.put("resolvedByUserId", userId != null ? userId.toString() : null);
            payload.put("resolvedByUsername", userName);
            payload.put("timestamp", LocalDateTime.now().toString());

            com.erp.workflow.automation.dto.request.PublishDomainEventRequest eventReq =
                    com.erp.workflow.automation.dto.request.PublishDomainEventRequest.builder()
                            .eventName(eventName)
                            .documentType(txn.getDocumentType())
                            .documentId(txn.getDocumentId() != null ? txn.getDocumentId().toString() : null)
                            .documentNumber(txn.getDocumentNumber())
                            .sourceService("workflow-service")
                            .payload(payload)
                            .build();

            log.info("Bridging post-approval event '{}' into Automation Studio for document {}:{}",
                    eventName, txn.getDocumentType(), txn.getDocumentNumber());

            automationWorkflowService.triggerWorkflowsByEvent(txn.getCompanyId(), eventReq, userId, userName != null ? userName : "system");
        } catch (Exception ex) {
            log.warn("Failed to bridge domain event '{}' to Automation Studio (non-blocking): {}", eventName, ex.getMessage());
        }
    }
}
