package com.erp.workflow.automation.retention;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.repository.AutomationBranchCoordinationRepository;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.erp.workflow.automation.repository.AutomationStepExecutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationRetentionServiceTest {

    private AutomationRetentionService retentionService;
    private AutomationExecutionRepository executionRepository;
    private AutomationStepExecutionRepository stepExecutionRepository;
    private AutomationBranchCoordinationRepository branchCoordinationRepository;

    private Map<UUID, AutomationExecution> executionStore;
    private Set<UUID> deletedStepExecutionIds;
    private Set<UUID> deletedBranchCoordinationIds;

    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        executionStore = new HashMap<>();
        deletedStepExecutionIds = new HashSet<>();
        deletedBranchCoordinationIds = new HashSet<>();

        // Create 2 old completed executions (45 days old)
        AutomationExecution old1 = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .status(AutomationExecutionStatus.COMPLETED)
                .completedAt(LocalDateTime.now().minusDays(45))
                .build();
        AutomationExecution old2 = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .status(AutomationExecutionStatus.FAILED)
                .completedAt(LocalDateTime.now().minusDays(35))
                .build();

        // Create 1 recent completed execution (5 days old)
        AutomationExecution recent = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .status(AutomationExecutionStatus.COMPLETED)
                .completedAt(LocalDateTime.now().minusDays(5))
                .build();

        // Create 1 active RUNNING execution (started 40 days ago, e.g. long run)
        AutomationExecution active = AutomationExecution.builder()
                .id(UUID.randomUUID())
                .companyId(companyId)
                .status(AutomationExecutionStatus.RUNNING)
                .startedAt(LocalDateTime.now().minusDays(40))
                .build();

        executionStore.put(old1.getId(), old1);
        executionStore.put(old2.getId(), old2);
        executionStore.put(recent.getId(), recent);
        executionStore.put(active.getId(), active);

        executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("findOldTerminalExecutions".equals(name)) {
                        UUID cId = (UUID) args[0];
                        @SuppressWarnings("unchecked")
                        Collection<AutomationExecutionStatus> statuses = (Collection<AutomationExecutionStatus>) args[1];
                        LocalDateTime cutoff = (LocalDateTime) args[2];

                        return executionStore.values().stream()
                                .filter(e -> cId == null || cId.equals(e.getCompanyId()))
                                .filter(e -> statuses.contains(e.getStatus()))
                                .filter(e -> e.getCompletedAt() != null && e.getCompletedAt().isBefore(cutoff))
                                .toList();
                    } else if ("deleteAll".equals(name)) {
                        @SuppressWarnings("unchecked")
                        Iterable<AutomationExecution> entities = (Iterable<AutomationExecution>) args[0];
                        for (AutomationExecution e : entities) {
                            executionStore.remove(e.getId());
                        }
                        return null;
                    }
                    return null;
                }
        );

        stepExecutionRepository = (AutomationStepExecutionRepository) Proxy.newProxyInstance(
                AutomationStepExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationStepExecutionRepository.class},
                (proxy, method, args) -> {
                    if ("deleteByExecution_IdIn".equals(method.getName())) {
                        @SuppressWarnings("unchecked")
                        Collection<UUID> ids = (Collection<UUID>) args[0];
                        deletedStepExecutionIds.addAll(ids);
                    }
                    return null;
                }
        );

        branchCoordinationRepository = (AutomationBranchCoordinationRepository) Proxy.newProxyInstance(
                AutomationBranchCoordinationRepository.class.getClassLoader(),
                new Class<?>[]{AutomationBranchCoordinationRepository.class},
                (proxy, method, args) -> {
                    if ("deleteByExecution_IdIn".equals(method.getName())) {
                        @SuppressWarnings("unchecked")
                        Collection<UUID> ids = (Collection<UUID>) args[0];
                        deletedBranchCoordinationIds.addAll(ids);
                    }
                    return null;
                }
        );

        retentionService = new AutomationRetentionService(
                executionRepository,
                stepExecutionRepository,
                branchCoordinationRepository
        );
    }

    @Test
    @DisplayName("Should purge old terminal executions and keep active or recent ones")
    void testCleanupOldExecutions() {
        AutomationRetentionReport report = retentionService.cleanupOldExecutionsForTenant(companyId, 30);

        assertNotNull(report);
        assertEquals(2, report.getDeletedExecutionsCount(), "Should delete the 2 old terminal executions");
        assertEquals(2, executionStore.size(), "Should keep recent execution and active running execution");

        assertTrue(executionStore.values().stream().anyMatch(e -> e.getStatus() == AutomationExecutionStatus.RUNNING));
        assertTrue(executionStore.values().stream().anyMatch(e -> e.getStatus() == AutomationExecutionStatus.COMPLETED && e.getCompletedAt().isAfter(LocalDateTime.now().minusDays(10))));

        assertEquals(2, deletedStepExecutionIds.size());
        assertEquals(2, deletedBranchCoordinationIds.size());
    }
}
