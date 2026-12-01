package com.erp.workflow.automation.controller;

import com.erp.workflow.automation.dto.request.TriggerAutomationExecutionRequest;
import com.erp.workflow.automation.dto.response.AutomationExecutionResponse;
import com.erp.workflow.automation.engine.runtime.DurableExecutionCoordinator;
import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationTriggerSource;
import com.erp.workflow.automation.service.AutomationExecutionHistoryService;
import com.erp.workflow.common.dto.ApiRequest;
import com.erp.workflow.common.dto.ApiResponse;
import com.erp.workflow.security.authorization.AuthenticatedUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AutomationExecutionHistoryControllerTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(UUID companyId, UUID userId) {
        AuthenticatedUser principal = AuthenticatedUser.builder()
                .userId(userId)
                .username("tester")
                .companyId(companyId)
                .roles(List.of("COMPANY_ADMIN"))
                .permissions(List.of())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of())
        );
    }

    private static class RecordingExecutionCoordinator extends DurableExecutionCoordinator {
        final List<UUID> executedIds = new ArrayList<>();
        final Map<UUID, AutomationExecutionResponse> executionStore;

        RecordingExecutionCoordinator(Map<UUID, AutomationExecutionResponse> executionStore) {
            super(null, null, null, null, null, new ObjectMapper());
            this.executionStore = executionStore;
        }

        @Override
        public AutomationExecution executeRun(UUID executionId, UUID companyId) {
            executedIds.add(executionId);
            AutomationExecutionResponse existing = executionStore.get(executionId);
            if (existing != null) {
                executionStore.put(executionId, AutomationExecutionResponse.builder()
                        .id(existing.getId())
                        .companyId(existing.getCompanyId())
                        .workflowId(existing.getWorkflowId())
                        .status(AutomationExecutionStatus.COMPLETED)
                        .durationMs(42L)
                        .triggerSource(existing.getTriggerSource())
                        .build());
            }
            return AutomationExecution.builder()
                    .id(executionId)
                    .companyId(companyId)
                    .status(AutomationExecutionStatus.COMPLETED)
                    .build();
        }
    }

    private AutomationExecutionHistoryService createStubService(
            Map<UUID, AutomationExecutionResponse> executionStore,
            AutomationExecutionStatus initialStatus) {
        return (AutomationExecutionHistoryService) Proxy.newProxyInstance(
                AutomationExecutionHistoryService.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionHistoryService.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("triggerExecution".equals(name)) {
                        UUID wfId = (UUID) args[0];
                        UUID compId = (UUID) args[1];
                        TriggerAutomationExecutionRequest req = (TriggerAutomationExecutionRequest) args[2];
                        UUID execId = UUID.randomUUID();
                        AutomationExecutionResponse created = AutomationExecutionResponse.builder()
                                .id(execId)
                                .companyId(compId)
                                .workflowId(wfId)
                                .status(initialStatus)
                                .triggerSource(req != null ? req.getTriggerSource() : AutomationTriggerSource.MANUAL_TEST)
                                .build();
                        executionStore.put(execId, created);
                        return created;
                    }
                    if ("getExecution".equals(name)) {
                        UUID execId = (UUID) args[0];
                        return executionStore.get(execId);
                    }
                    return null;
                }
        );
    }

    @Test
    void triggerExecution_dispatchesQueuedRunToDurableCoordinatorAndReturnsCompletedStatus() {
        UUID companyId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mockAuth(companyId, userId);

        Map<UUID, AutomationExecutionResponse> store = new HashMap<>();
        AutomationExecutionHistoryService stubService = createStubService(store, AutomationExecutionStatus.QUEUED);
        RecordingExecutionCoordinator coordinator = new RecordingExecutionCoordinator(store);

        AutomationExecutionHistoryController controller = new AutomationExecutionHistoryController(stubService, null);
        controller.setExecutionCoordinator(coordinator);

        TriggerAutomationExecutionRequest req = TriggerAutomationExecutionRequest.builder()
                .triggerSource(AutomationTriggerSource.MANUAL_TEST)
                .triggerPayload("{\"orderId\":\"SO-1\",\"amount\":60000}")
                .build();
        ApiRequest<TriggerAutomationExecutionRequest> apiReq = new ApiRequest<>();
        apiReq.setData(req);

        ResponseEntity<ApiResponse<AutomationExecutionResponse>> response =
                controller.triggerExecution(workflowId, apiReq, companyId);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(AutomationExecutionStatus.COMPLETED, response.getBody().getData().getStatus());
        assertEquals(42L, response.getBody().getData().getDurationMs());
        assertEquals(1, coordinator.executedIds.size());
        assertEquals(response.getBody().getData().getId(), coordinator.executedIds.get(0));
    }

    @Test
    void triggerExecution_skipsCoordinatorWhenIdempotentReplayAlreadyCompleted() {
        UUID companyId = UUID.randomUUID();
        UUID workflowId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mockAuth(companyId, userId);

        Map<UUID, AutomationExecutionResponse> store = new HashMap<>();
        AutomationExecutionHistoryService stubService = createStubService(store, AutomationExecutionStatus.COMPLETED);
        RecordingExecutionCoordinator coordinator = new RecordingExecutionCoordinator(store);

        AutomationExecutionHistoryController controller = new AutomationExecutionHistoryController(stubService, null);
        controller.setExecutionCoordinator(coordinator);

        ApiRequest<TriggerAutomationExecutionRequest> apiReq = new ApiRequest<>();
        apiReq.setData(new TriggerAutomationExecutionRequest());

        ResponseEntity<ApiResponse<AutomationExecutionResponse>> response =
                controller.triggerExecution(workflowId, apiReq, companyId);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertEquals(AutomationExecutionStatus.COMPLETED, response.getBody().getData().getStatus());
        assertTrue(coordinator.executedIds.isEmpty());
    }
}
