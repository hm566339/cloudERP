package com.erp.workflow.automation.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRetentionReport {
    private int retentionDays;
    private LocalDateTime cutoffDateTime;
    private int deletedExecutionsCount;
    private int deletedStepsCount;
    private long executionDurationMs;
}
