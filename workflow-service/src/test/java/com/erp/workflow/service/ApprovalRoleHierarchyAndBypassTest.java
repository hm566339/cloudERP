package com.erp.workflow.service;

import com.erp.workflow.callback.WorkflowCallbackService;
import com.erp.workflow.dto.request.ApproveTaskRequest;
import com.erp.workflow.dto.request.SubmitWorkflowRequest;
import com.erp.workflow.dto.response.WorkflowTaskResponse;
import com.erp.workflow.dto.response.WorkflowTransactionResponse;
import com.erp.workflow.dto.response.WorkflowUiDetailsResponse;
import com.erp.workflow.entity.*;
import com.erp.workflow.enums.WorkflowActionType;
import com.erp.workflow.enums.WorkflowExecutionType;
import com.erp.workflow.enums.WorkflowTaskStatus;
import com.erp.workflow.exception.UnauthorizedWorkflowActionException;
import com.erp.workflow.repository.*;
import com.erp.workflow.security.CurrentUserContext;
import com.erp.workflow.security.UserPrincipal;
import com.erp.workflow.security.authorization.AuthenticatedUser;
import com.erp.workflow.security.dto.sso.RoleResponse;
import com.erp.workflow.security.dto.sso.TokenVerifyResponse;
import com.erp.workflow.security.dto.sso.UserResponse;
import com.erp.workflow.service.impl.WorkflowExecutionServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApprovalRoleHierarchyAndBypassTest {

    @Mock private WorkflowTransactionRepository transactionRepository;
    @Mock private WorkflowDefinitionRepository definitionRepository;
    @Mock private WorkflowStageRepository stageRepository;
    @Mock private WorkflowApproverRepository approverRepository;
    @Mock private WorkflowTaskRepository taskRepository;
    @Mock private WorkflowActionRepository actionRepository;
    @Mock private WorkflowCommentRepository commentRepository;
    @Mock private WorkflowAttachmentRepository attachmentRepository;
    @Mock private WorkflowCallbackService callbackService;
    @Mock private WorkflowNotificationService notificationService;
    @Mock private WorkflowSlaService slaService;
    @Mock private WorkflowDefinitionService definitionService;
    @Mock private WorkflowFormSchemaService formSchemaService;

    @InjectMocks
    private WorkflowExecutionServiceImpl executionService;

    private UUID companyA;
    private UUID companyB;
    private UUID initiatorId;
    private UUID actingUserId;

    @BeforeEach
    void setUp() {
        companyA = UUID.randomUUID();
        companyB = UUID.randomUUID();
        initiatorId = UUID.randomUUID();
        actingUserId = UUID.randomUUID();
        CurrentUserContext.clear();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(UUID userId, UUID companyId, List<String> roles) {
        UserPrincipal principal = UserPrincipal.builder()
                .userId(userId)
                .companyId(companyId)
                .username("user-" + userId.toString().substring(0, 6))
                .roles(roles)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList()));
        CurrentUserContext.setUserId(userId);
        CurrentUserContext.setCompanyId(companyId);
    }

    private WorkflowTask buildPendingRoleTask(UUID companyId, String assignedRole) {
        WorkflowDefinition def = WorkflowDefinition.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflowCode("QUOTATION_APPROVAL")
                .moduleName("SALES")
                .documentType("QUOTATION")
                .isActive(true)
                .build();
        WorkflowStage stage = WorkflowStage.builder()
                .id(UUID.randomUUID())
                .workflowDefinition(def)
                .stageCode("STAGE_1")
                .stageName("Sales Manager Approval")
                .sequenceNo(1)
                .executionType(WorkflowExecutionType.SEQUENTIAL)
                .isActive(true)
                .build();
        WorkflowTransaction txn = WorkflowTransaction.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .workflowDefinition(def)
                .moduleName("SALES")
                .documentType("QUOTATION")
                .documentId(UUID.randomUUID())
                .documentNumber("QTN-1001")
                .currentStage(stage)
                .status("PENDING")
                .initiatedBy(initiatorId)
                .initiatedByName("Sales Rep")
                .version(0L)
                .build();
        return WorkflowTask.builder()
                .id(UUID.randomUUID())
                .workflowTransaction(txn)
                .workflowStage(stage)
                .assignedRoleName(assignedRole)
                .taskStatus(WorkflowTaskStatus.PENDING)
                .assignedAt(LocalDateTime.now())
                .version(0L)
                .build();
    }

    @Test
    void salesManagerCanApproveSalesManagerRequest() {
        WorkflowTask task = buildPendingRoleTask(companyA, "SALES_MANAGER");
        authenticateAs(actingUserId, companyA, List.of("SALES_MANAGER"));

        when(taskRepository.findByIdAndIsDeletedFalse(task.getId())).thenReturn(Optional.of(task));
        when(taskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.countByWorkflowTransactionIdAndWorkflowStageIdAndTaskStatusAndIsDeletedFalse(
                any(), any(), eq(WorkflowTaskStatus.PENDING))).thenReturn(0L);

        WorkflowTaskResponse res = executionService.approveTask(
                task.getId(),
                ApproveTaskRequest.builder().comments("Approved by manager").build(),
                actingUserId,
                "Sales Manager",
                companyA);

        assertEquals(WorkflowTaskStatus.APPROVED, res.getTaskStatus());
        ArgumentCaptor<WorkflowAction> actionCaptor = ArgumentCaptor.forClass(WorkflowAction.class);
        verify(actionRepository).save(actionCaptor.capture());
        assertNull(actionCaptor.getValue().getMetadata());
        assertEquals("Approved by manager", actionCaptor.getValue().getComments());
    }

    @Test
    void ownerCanSeeAndApproveSalesManagerRequestWithOverrideAuditLog() {
        WorkflowTask task = buildPendingRoleTask(companyA, "SALES_MANAGER");
        WorkflowTransaction txn = task.getWorkflowTransaction();
        authenticateAs(actingUserId, companyA, List.of("OWNER"));

        // 1. Pending inbox returns subordinate tasks scoped to companyA
        when(taskRepository.findAllTasksByCompany(eq(companyA), eq(WorkflowTaskStatus.PENDING), any()))
                .thenReturn(new PageImpl<>(List.of(task)));
        Page<WorkflowTaskResponse> inbox = executionService.getUserTasks(
                actingUserId, List.of("OWNER"), WorkflowTaskStatus.PENDING, companyA, PageRequest.of(0, 10));
        assertEquals(1, inbox.getTotalElements());
        assertEquals("SALES_MANAGER", inbox.getContent().get(0).getAssignedRoleName());

        // 2. UI details grant APPROVE/REJECT to OWNER
        when(transactionRepository.findByIdAndCompanyIdAndIsDeletedFalse(txn.getId(), companyA))
                .thenReturn(Optional.of(txn));
        when(taskRepository.findByWorkflowTransactionIdAndIsDeletedFalseOrderByAssignedAtAsc(txn.getId()))
                .thenReturn(List.of(task));
        when(commentRepository.findByWorkflowTransactionIdAndIsDeletedFalseOrderByCreatedAtAsc(txn.getId()))
                .thenReturn(Collections.emptyList());
        when(actionRepository.findByWorkflowTransactionIdOrderByCreatedAtAsc(txn.getId()))
                .thenReturn(Collections.emptyList());

        WorkflowUiDetailsResponse ui = executionService.getUiDetails(
                txn.getId(), companyA, actingUserId, List.of("OWNER"));
        assertTrue(ui.getPermittedActions().isCanApprove());
        assertTrue(ui.getPermittedActions().isCanReject());

        // 3. OWNER approves and override audit log is recorded
        when(taskRepository.findByIdAndIsDeletedFalse(task.getId())).thenReturn(Optional.of(task));
        when(taskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.countByWorkflowTransactionIdAndWorkflowStageIdAndTaskStatusAndIsDeletedFalse(
                any(), any(), eq(WorkflowTaskStatus.PENDING))).thenReturn(0L);

        WorkflowTaskResponse approved = executionService.approveTask(
                task.getId(),
                ApproveTaskRequest.builder().comments("Urgent deal").build(),
                actingUserId,
                "Company Owner",
                companyA);

        assertEquals(WorkflowTaskStatus.APPROVED, approved.getTaskStatus());
        ArgumentCaptor<WorkflowAction> actionCaptor = ArgumentCaptor.forClass(WorkflowAction.class);
        verify(actionRepository).save(actionCaptor.capture());
        WorkflowAction audit = actionCaptor.getValue();
        assertEquals(WorkflowActionType.APPROVE, audit.getActionType());
        assertTrue(audit.getComments().contains("OWNER (Override)"));
        assertTrue(audit.getComments().contains("SALES_MANAGER"));
        assertNotNull(audit.getMetadata());
        assertTrue(audit.getMetadata().contains("\"approvedByRole\":\"OWNER (Override)\""));
    }

    @Test
    void unauthorizedRoleIsBlockedWithForbidden() {
        WorkflowTask task = buildPendingRoleTask(companyA, "SALES_MANAGER");
        authenticateAs(actingUserId, companyA, List.of("SALES_EXECUTIVE"));

        when(taskRepository.findByIdAndIsDeletedFalse(task.getId())).thenReturn(Optional.of(task));

        assertThrows(UnauthorizedWorkflowActionException.class, () ->
                executionService.approveTask(
                        task.getId(),
                        ApproveTaskRequest.builder().comments("Attempt").build(),
                        actingUserId,
                        "Sales Exec",
                        companyA));
        verify(actionRepository, never()).save(any());
    }

    @Test
    void crossTenantOwnerIsBlockedWithForbidden() {
        WorkflowTask taskInCompanyA = buildPendingRoleTask(companyA, "SALES_MANAGER");
        authenticateAs(actingUserId, companyB, List.of("OWNER"));

        when(taskRepository.findByIdAndIsDeletedFalse(taskInCompanyA.getId()))
                .thenReturn(Optional.of(taskInCompanyA));

        assertThrows(UnauthorizedWorkflowActionException.class, () ->
                executionService.approveTask(
                        taskInCompanyA.getId(),
                        ApproveTaskRequest.builder().comments("Cross tenant").build(),
                        actingUserId,
                        "Company B Owner",
                        companyB));
        verify(actionRepository, never()).save(any());
    }

    @Test
    void creatorHoldingParentOrTargetRoleAutoApprovesOnSubmit() {
        WorkflowDefinition def = WorkflowDefinition.builder()
                .id(UUID.randomUUID())
                .companyId(companyA)
                .workflowCode("QUOTATION_FLOW")
                .moduleName("SALES")
                .documentType("QUOTATION")
                .isApprovalRequired(true)
                .isActive(true)
                .build();
        WorkflowStage stage = WorkflowStage.builder()
                .id(UUID.randomUUID())
                .workflowDefinition(def)
                .stageCode("MGR_APPROVAL")
                .stageName("Manager Approval")
                .sequenceNo(1)
                .executionType(WorkflowExecutionType.SEQUENTIAL)
                .isActive(true)
                .build();

        authenticateAs(initiatorId, companyA, List.of("OWNER"));

        when(transactionRepository.findByCompanyIdAndDocumentTypeAndDocumentIdAndIsDeletedFalse(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(definitionRepository.findActiveByModuleAndDocumentType(companyA, "SALES", "QUOTATION"))
                .thenReturn(List.of(def));
        when(stageRepository.findByWorkflowDefinitionIdAndIsDeletedFalseOrderBySequenceNoAsc(def.getId()))
                .thenReturn(List.of(stage));
        when(transactionRepository.save(any())).thenAnswer(inv -> {
            WorkflowTransaction t = inv.getArgument(0);
            if (t.getId() == null) t.setId(UUID.randomUUID());
            return t;
        });
        when(actionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitWorkflowRequest req = SubmitWorkflowRequest.builder()
                .companyId(companyA)
                .moduleName("SALES")
                .documentType("QUOTATION")
                .documentId(UUID.randomUUID())
                .documentNumber("QTN-2026-01")
                .initiatedBy(initiatorId)
                .initiatedByName("Kasera Owner")
                .amount(new BigDecimal("50000"))
                .metadata(Map.of("approverRole", "SALES_MANAGER", "createdByRole", "OWNER"))
                .build();

        WorkflowTransactionResponse res = executionService.submitWorkflow(req);

        assertEquals("APPROVED", res.getStatus());
        verify(taskRepository, never()).save(any());
        verify(callbackService).triggerCallback(any(), eq("APPROVED"), contains("OWNER"), eq(initiatorId), eq("Kasera Owner"));
    }

    @Test
    void midTierParentRoleFromSsoSubordinatesCanViewAndApproveChildRoleTask() {
        WorkflowTask task = buildPendingRoleTask(companyA, "CUSTOM_TEAM_LEAD");

        TokenVerifyResponse verify = TokenVerifyResponse.builder()
                .valid(true)
                .user(UserResponse.builder()
                        .id(actingUserId)
                        .companyId(companyA)
                        .username("dept-head")
                        .role(List.of(RoleResponse.builder()
                                .id(UUID.randomUUID())
                                .name("DEPT_HEAD")
                                .status(true)
                                .subordinateRoleNames(List.of("CUSTOM_TEAM_LEAD"))
                                .build()))
                        .build())
                .build();
        AuthenticatedUser principal = AuthenticatedUser.from(verify);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, Collections.emptyList()));
        CurrentUserContext.setUserId(actingUserId);
        CurrentUserContext.setCompanyId(companyA);

        // 1. Inbox queries expanded roles including inherited CUSTOM_TEAM_LEAD
        when(taskRepository.findUserTasksByCompany(
                eq(companyA), eq(actingUserId),
                argThat(list -> list.contains("DEPT_HEAD") && list.contains("CUSTOM_TEAM_LEAD")),
                eq(WorkflowTaskStatus.PENDING), any()))
                .thenReturn(new PageImpl<>(List.of(task)));

        Page<WorkflowTaskResponse> inbox = executionService.getUserTasks(
                actingUserId, List.of("DEPT_HEAD"), WorkflowTaskStatus.PENDING, companyA, PageRequest.of(0, 10));
        assertEquals(1, inbox.getTotalElements());

        // 2. Approve succeeds and records DEPT_HEAD (Override)
        when(taskRepository.findByIdAndIsDeletedFalse(task.getId())).thenReturn(Optional.of(task));
        when(taskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(actionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.countByWorkflowTransactionIdAndWorkflowStageIdAndTaskStatusAndIsDeletedFalse(
                any(), any(), eq(WorkflowTaskStatus.PENDING))).thenReturn(0L);

        WorkflowTaskResponse approved = executionService.approveTask(
                task.getId(),
                ApproveTaskRequest.builder().comments("Approved by dept head").build(),
                actingUserId,
                "Department Head",
                companyA);

        assertEquals(WorkflowTaskStatus.APPROVED, approved.getTaskStatus());
        ArgumentCaptor<WorkflowAction> actionCaptor = ArgumentCaptor.forClass(WorkflowAction.class);
        verify(actionRepository).save(actionCaptor.capture());
        assertTrue(actionCaptor.getValue().getComments().contains("DEPT_HEAD (Override)"));
        assertTrue(actionCaptor.getValue().getMetadata().contains("\"approvedByRole\":\"DEPT_HEAD (Override)\""));
    }
}
