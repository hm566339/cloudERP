package com.erp.workflow.automation.security;

import com.erp.workflow.automation.entity.AutomationExecution;
import com.erp.workflow.automation.enums.AutomationExecutionStatus;
import com.erp.workflow.automation.repository.AutomationExecutionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AutomationSecurityServiceTest {

    private AutomationSecurityService securityService;
    private AutomationExecutionRepository executionRepository;
    private ObjectMapper objectMapper;
    private List<AutomationExecution> runningExecutions;
    private UUID companyId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        objectMapper = new ObjectMapper();
        runningExecutions = new ArrayList<>();

        executionRepository = (AutomationExecutionRepository) Proxy.newProxyInstance(
                AutomationExecutionRepository.class.getClassLoader(),
                new Class<?>[]{AutomationExecutionRepository.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("searchExecutions".equals(name)) {
                        return new PageImpl<>(runningExecutions);
                    }
                    return null;
                }
        );

        securityService = new AutomationSecurityService(executionRepository, objectMapper);
    }

    @Test
    @DisplayName("Should accept valid graph under node quota")
    void testAcceptValidGraphQuotas() {
        String validGraph = """
        {
            "nodes": [
                { "id": "t1", "type": "trigger" },
                { "id": "s1", "type": "transform:set" }
            ],
            "edges": []
        }
        """;
        assertDoesNotThrow(() -> securityService.validateGraphQuotas(validGraph));
    }

    @Test
    @DisplayName("Should reject workflow graph exceeding maximum node quota (100 nodes)")
    void testRejectExceededNodeQuota() {
        StringBuilder sb = new StringBuilder("{\"nodes\":[");
        for (int i = 0; i < 105; i++) {
            if (i > 0) sb.append(",");
            sb.append("{\"id\":\"n").append(i).append("\",\"type\":\"set\"}");
        }
        sb.append("],\"edges\":[]}");

        AutomationQuotaExceededException ex = assertThrows(
                AutomationQuotaExceededException.class,
                () -> securityService.validateGraphQuotas(sb.toString())
        );
        assertTrue(ex.getMessage().contains("exceeds maximum allowed quota of 100 nodes"));
    }

    @Test
    @DisplayName("Should reject workflow graph exceeding 1MB size limit")
    void testRejectExceededGraphSizeQuota() {
        // Construct 1.1MB dummy string
        char[] large = new char[1_150_000];
        Arrays.fill(large, 'a');
        String largeGraph = "{\"dummy\":\"" + new String(large) + "\"}";

        AutomationQuotaExceededException ex = assertThrows(
                AutomationQuotaExceededException.class,
                () -> securityService.validateGraphQuotas(largeGraph)
        );
        assertTrue(ex.getMessage().contains("exceeds maximum allowed quota of 1024 KB"));
    }

    @Test
    @DisplayName("Should reject payload exceeding 5MB limit")
    void testRejectExceededPayloadQuota() {
        char[] large = new char[5_300_000];
        Arrays.fill(large, 'x');
        String largePayload = "{\"data\":\"" + new String(large) + "\"}";

        AutomationQuotaExceededException ex = assertThrows(
                AutomationQuotaExceededException.class,
                () -> securityService.validatePayloadQuota(largePayload)
        );
        assertTrue(ex.getMessage().contains("exceeds maximum allowed quota of 5 MB"));
    }

    @Test
    @DisplayName("Should permit execution when tenant has under 10 concurrent active runs")
    void testPermitConcurrencyUnderLimit() {
        runningExecutions.clear();
        for (int i = 0; i < 5; i++) {
            runningExecutions.add(AutomationExecution.builder().id(UUID.randomUUID()).build());
        }
        assertDoesNotThrow(() -> securityService.validateExecutionConcurrency(companyId));
    }

    @Test
    @DisplayName("Should reject execution when tenant reaches maximum concurrent active runs (10)")
    void testRejectExceededConcurrencyLimit() {
        runningExecutions.clear();
        for (int i = 0; i < 10; i++) {
            runningExecutions.add(AutomationExecution.builder().id(UUID.randomUUID()).build());
        }

        AutomationQuotaExceededException ex = assertThrows(
                AutomationQuotaExceededException.class,
                () -> securityService.validateExecutionConcurrency(companyId)
        );
        assertTrue(ex.getMessage().contains("Tenant concurrency limit reached"));
    }
}
