package com.erp.workflow.automation.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemTemplateSyncResultResponse {

    private int templatesEvaluated;
    private int companiesTargeted;
    private int workflowsProvisioned;
    private int skippedExisting;
    private int failedCompanies;
    private LocalDateTime syncedAt;

    @Builder.Default
    private List<String> details = new ArrayList<>();
}
