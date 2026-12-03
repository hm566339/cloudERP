package com.erp.workflow.automation.service;

import com.erp.workflow.automation.compiler.DagCompiler;
import com.erp.workflow.automation.compiler.model.CompiledDag;
import com.erp.workflow.automation.dto.response.AutomationWorkflowResponse;
import com.erp.workflow.automation.engine.expression.RestrictedExpressionEvaluator;
import com.erp.workflow.automation.engine.node.AutomationNodeRegistry;
import com.erp.workflow.automation.engine.node.handlers.ErpActionNodeHandler;
import com.erp.workflow.automation.engine.node.handlers.IfConditionHandler;
import com.erp.workflow.automation.engine.node.handlers.SetTransformHandler;
import com.erp.workflow.automation.engine.node.handlers.TriggerNodeHandler;
import com.erp.workflow.automation.engine.runtime.AutomationScheduleRunner;
import com.erp.workflow.automation.engine.runtime.DurableExecutionCoordinator;
import com.erp.workflow.automation.entity.*;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.automation.repository.*;
import com.erp.workflow.automation.service.impl.SystemAdminAutomationTemplateServiceImpl;
import com.erp.workflow.integration.account.GstComplianceContextClient;
import com.erp.workflow.integration.communication.CommunicationServiceClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class GstAutomationExecutionTest {

    private Map<UUID, AutomationWorkflow> workflowStore;
    private Map<UUID, AutomationExecution> executionStore;
    private Map<UUID, AutomationStepExecution> stepStore;
    private Map<UUID, AutomationSchedule> scheduleStore;
    private List<String> dispatchedSubjects;

    private DagCompiler dagCompiler;
    private SystemAdminAutomationTemplateServiceImpl templateService;
    private AutomationScheduleRunner scheduleRunner;

    @BeforeEach
    void setUp() {
        workflowStore = new LinkedHashMap<>();
        executionStore = new LinkedHashMap<>();
        stepStore = new LinkedHashMap<>();
        scheduleStore = new LinkedHashMap<>();
        dispatchedSubjects = new ArrayList<>();

        ObjectMapper objectMapper = new ObjectMapper();
        dagCompiler = new DagCompiler(objectMapper);

        AutomationWorkflowRepository workflowRepo = (AutomationWorkflowRepository) Proxy.newProxyInstance(
                AutomationWorkflowRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationWorkflow w = (AutomationWorkflow) args[0];
                        if (w.getId() == null) w.setId(UUID.randomUUID());
                        workflowStore.put(w.getId(), w);
                        return w;
                    }
                    if ("findByIsSystemTemplateTrueAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("findByIsSystemTemplateTrueAndStatusAndIsDeletedFalseOrderByCreatedAtAsc".equals(m)) {
                        AutomationWorkflowStatus st = (AutomationWorkflowStatus) args[0];
                        return workflowStore.values().stream()
                                .filter(w -> w.isSystemTemplate() && w.getStatus() == st && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    if ("existsByTemplateKeyAndIsSystemTemplateTrueAndIsDeletedFalse".equals(m)) {
                        String key = (String) args[0];
                        return workflowStore.values().stream()
                                .anyMatch(w -> w.isSystemTemplate() && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndTemplateKeyAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String key = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && key.equals(w.getTemplateKey()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndSourceTemplateIdAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        UUID src = (UUID) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> !w.isSystemTemplate() && cId.equals(w.getCompanyId()) && src.equals(w.getSourceTemplateId()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("existsByCompanyIdAndNameAndIsDeletedFalse".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String name = (String) args[1];
                        return workflowStore.values().stream()
                                .anyMatch(w -> cId.equals(w.getCompanyId()) && name.equalsIgnoreCase(w.getName()) && !Boolean.TRUE.equals(w.getIsDeleted()));
                    }
                    if ("findByTriggerTypeAndStatusAndIsSystemTemplateFalseAndIsDeletedFalse".equals(m)) {
                        AutomationTriggerType tt = (AutomationTriggerType) args[0];
                        AutomationWorkflowStatus st = (AutomationWorkflowStatus) args[1];
                        return workflowStore.values().stream()
                                .filter(w -> !w.isSystemTemplate() && w.getTriggerType() == tt && w.getStatus() == st && !Boolean.TRUE.equals(w.getIsDeleted()))
                                .toList();
                    }
                    return null;
                }
        );

        AutomationWorkflowVersionRepository versionRepo = (AutomationWorkflowVersionRepository) Proxy.newProxyInstance(
                AutomationWorkflowVersionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationWorkflowVersionRepository.class},
                (proxy, method, args) -> {
                    if ("save".equals(method.getName())) {
                        AutomationWorkflowVersion v = (AutomationWorkflowVersion) args[0];
                        if (v.getId() == null) v.setId(UUID.randomUUID());
                        return v;
                    }
                    if ("findTopByWorkflow_IdAndCompanyIdOrderByVersionNumberDesc".equals(method.getName())) {
                        return Optional.empty();
                    }
                    return null;
                }
        );

        AutomationExecutionRepository execRepo = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationExecution e = (AutomationExecution) args[0];
                        if (e.getId() == null) e.setId(UUID.randomUUID());
                        executionStore.put(e.getId(), e);
                        return e;
                    }
                    if ("findByIdAndCompanyId".equals(m)) {
                        UUID id = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        AutomationExecution e = executionStore.get(id);
                        return (e != null && cId.equals(e.getCompanyId())) ? Optional.of(e) : Optional.empty();
                    }
                    return null;
                }
        );

        AutomationStepExecutionRepository stepRepo = (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    if ("save".equals(method.getName())) {
                        AutomationStepExecution s = (AutomationStepExecution) args[0];
                        if (s.getId() == null) s.setId(UUID.randomUUID());
                        stepStore.put(s.getId(), s);
                        return s;
                    }
                    if ("findByExecution_IdOrderByCreatedAtAsc".equals(method.getName())) {
                        UUID execId = (UUID) args[0];
                        return stepStore.values().stream()
                                .filter(s -> s.getExecution() != null && execId.equals(s.getExecution().getId()))
                                .toList();
                    }
                    if (method.getReturnType().equals(Optional.class)) return Optional.empty();
                    if (method.getReturnType().equals(List.class)) return List.of();
                    return null;
                }
        );

        AutomationBranchCoordinationRepository branchRepo = (AutomationBranchCoordinationRepository) Proxy.newProxyInstance(
                AutomationBranchCoordinationRepository.class.getClassLoader(),
                new Class<?>[]{AutomationBranchCoordinationRepository.class},
                (proxy, method, args) -> {
                    if (method.getReturnType().equals(Optional.class)) return Optional.empty();
                    if (method.getReturnType().equals(List.class)) return List.of();
                    if ("save".equals(method.getName())) return args[0];
                    return null;
                }
        );

        AutomationScheduleRepository scheduleRepo = (AutomationScheduleRepository) Proxy.newProxyInstance(
                AutomationScheduleRepository.class.getClassLoader(),
                new Class<?>[]{AutomationScheduleRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        AutomationSchedule s = (AutomationSchedule) args[0];
                        if (s.getId() == null) s.setId(UUID.randomUUID());
                        scheduleStore.put(s.getId(), s);
                        return s;
                    }
                    if ("findByWorkflow_IdAndCompanyId".equals(m)) {
                        UUID wfId = (UUID) args[0];
                        UUID cId = (UUID) args[1];
                        return scheduleStore.values().stream()
                                .filter(s -> s.getWorkflow() != null && wfId.equals(s.getWorkflow().getId()) && cId.equals(s.getCompanyId()))
                                .findFirst();
                    }
                    return null;
                }
        );

        RestrictedExpressionEvaluator evaluator = new RestrictedExpressionEvaluator();
        ErpActionNodeHandler erpHandler = new ErpActionNodeHandler(evaluator);
        erpHandler.setCommunicationServiceClient(new CommunicationServiceClient() {
            @Override
            public boolean postChatEvent(UUID companyId,
                                         String channelName,
                                         UUID senderId,
                                         String senderName,
                                         String eventType,
                                         UUID referenceId,
                                         String content,
                                         List<UUID> notifyUserIds,
                                         Boolean notifyChannelMembers,
                                         Boolean sendBellNotification,
                                         String notificationTitle,
                                         String notificationMessage,
                                         Map<String, Object> metadata) {
                dispatchedSubjects.add(notificationTitle + " :: " + content);
                return true;
            }
        });

        AutomationNodeRegistry nodeRegistry = new AutomationNodeRegistry(List.of(
                new TriggerNodeHandler(),
                new SetTransformHandler(evaluator),
                new IfConditionHandler(evaluator),
                erpHandler
        ));

        DurableExecutionCoordinator coordinator = new DurableExecutionCoordinator(
                execRepo, stepRepo, branchRepo, dagCompiler, nodeRegistry, objectMapper);

        GstComplianceContextClient gstClient = new GstComplianceContextClient(objectMapper) {
            @Override
            public Map<String, Object> fetchComplianceSummary(UUID companyId) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("companyId", companyId.toString());
                map.put("gstPeriod", "2026-12");
                map.put("taxableAmount", new BigDecimal("500000.00"));
                map.put("outputGst", new BigDecimal("90000.00"));
                map.put("availableItc", new BigDecimal("35000.00"));
                map.put("netGstPayable", new BigDecimal("55000.00"));
                map.put("latestGstr2bStatus", "RECONCILED");
                map.put("gstContextSource", "account-main-test");
                return map;
            }
        };

        templateService = new SystemAdminAutomationTemplateServiceImpl(workflowRepo, versionRepo, objectMapper);
        scheduleRunner = new AutomationScheduleRunner(
                workflowRepo, versionRepo, execRepo, scheduleRepo, coordinator, objectMapper);
        scheduleRunner.setGstComplianceContextClient(gstClient);
    }

    @Test
    void testGstWorkflowsCompileAndExecuteToCompletionOnSchedule() {
        List<AutomationWorkflowResponse> templates = templateService.listSystemTemplates();
        List<AutomationWorkflowResponse> gstTemplates = templates.stream()
                .filter(t -> "GST".equals(t.getFolderName()))
                .toList();
        assertEquals(3, gstTemplates.size());

        for (AutomationWorkflowResponse gstTpl : gstTemplates) {
            CompiledDag dag = dagCompiler.compile(gstTpl.getDraftGraph());
            assertNotNull(dag);
            assertFalse(dag.getTopologicalOrder().isEmpty());
        }

        UUID companyId = UUID.randomUUID();
        int provisioned = templateService.provisionDefaultWorkflowsForCompany(companyId);
        assertEquals(27, provisioned);

        // Run schedules exactly at 10th of month 09:00 Asia/Kolkata -> GSTR-1 & GSTR-3B reminder is due
        LocalDateTime tenthAtNine = LocalDateTime.of(2026, 12, 10, 9, 0);
        int triggered = scheduleRunner.runDueSchedulesAt(tenthAtNine);
        assertTrue(triggered >= 1);

        assertFalse(executionStore.isEmpty());
        assertTrue(executionStore.values().stream()
                .allMatch(e -> companyId.equals(e.getCompanyId()) && e.getStatus() == AutomationExecutionStatus.COMPLETED));
        assertTrue(dispatchedSubjects.stream().anyMatch(msg -> msg.contains("GSTR-1") && msg.contains("55000")),
                "Expected GSTR-1 & 55000 in dispatched messages, got: " + dispatchedSubjects);
    }
}
