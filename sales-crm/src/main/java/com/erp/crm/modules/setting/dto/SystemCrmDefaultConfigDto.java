package com.erp.crm.modules.setting.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemCrmDefaultConfigDto {

    private Integer slaFirstResponseHours;
    private Integer quotationValidityDays;
    private Integer leadQualificationScoreThreshold;
    private String baseCurrency;
    private Boolean autoAssignLeads;
    private Boolean autoConvertOnApproval;
    private Boolean enableDeduplication;
    private LocalTime businessHoursStart;
    private LocalTime businessHoursEnd;
    private String workingDays;
    private DefaultRoundRobinPoolDto defaultRoundRobinPool;
    private List<StarterTemplateDto> starterTemplates;
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DefaultRoundRobinPoolDto {
        private String poolCode;
        private String poolName;
        private String routingStrategy;
        private Boolean isActive;
        private Boolean isDefault;
        private Boolean isSystemDefault;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StarterTemplateDto {
        private String templateCode;
        private String name;
        private String triggerEvent;
        private String actionType;
        private String filterConditionsJson;
        private String actionPayloadJson;
        private String description;
        private Boolean enabled;
    }
}
