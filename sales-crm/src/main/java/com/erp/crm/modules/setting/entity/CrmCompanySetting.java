package com.erp.crm.modules.setting.entity;

import com.erp.crm.common.entity.BaseEntity;
import com.erp.crm.modules.automation.enums.RoundRobinStrategy;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcType;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "crm_company_setting")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CrmCompanySetting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "default_pipeline_id")
    @JsonAlias("defaultSalesPipelineId")
    private UUID defaultPipelineId;

    @Column(name = "default_lead_source_id")
    private UUID defaultLeadSourceId;

    @Builder.Default
    @Column(name = "auto_assign_leads", nullable = false)
    private Boolean autoAssignLeads = true;

    @Enumerated(EnumType.STRING)
        @Column(name = "round_robin_strategy", nullable = false)
    @Builder.Default
    private RoundRobinStrategy roundRobinStrategy = RoundRobinStrategy.ROUND_ROBIN;

    @Builder.Default
    @Column(name = "quotation_validity_days", nullable = false)
    @JsonAlias("defaultQuotationValidityDays")
    private Integer quotationValidityDays = 30;

    @Builder.Default
    @Column(name = "require_discount_approval", nullable = false)
    private Boolean requireDiscountApproval = true;

    @Builder.Default
    @Column(name = "discount_approval_threshold", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountApprovalThreshold = new BigDecimal("15.00");

    @Builder.Default
    @Column(name = "enable_deduplication", nullable = false)
    private Boolean enableDeduplication = true;

    @Builder.Default
    @Column(name = "dedup_match_fields")
    private String dedupMatchFields = "PHONE,EMAIL";

    @Builder.Default
    @Column(name = "base_currency", nullable = false, length = 3)
    @JsonAlias("defaultCurrency")
    private String baseCurrency = "INR";

    @Builder.Default
    @Column(name = "business_hours_start")
    private LocalTime businessHoursStart = LocalTime.of(9, 30);

    @Builder.Default
    @Column(name = "business_hours_end")
    private LocalTime businessHoursEnd = LocalTime.of(18, 30);

    @Builder.Default
    @Column(name = "working_days", length = 50)
    private String workingDays = "MON,TUE,WED,THU,FRI,SAT";

    @Builder.Default
    @Column(name = "sla_first_response_hours")
    @JsonAlias("firstTouchSlaHours")
    private Integer slaFirstResponseHours = 4;

    @Builder.Default
    @Column(name = "enable_ai_scoring", nullable = false)
    private Boolean enableAiScoring = false;

    @Column(name = "default_owner_user_id")
    private UUID defaultOwnerUserId;

    @Column(name = "default_round_robin_pool_id")
    private UUID defaultRoundRobinPoolId;

    @Builder.Default
    @Column(name = "lead_qualification_score_threshold", nullable = false)
    private Integer leadQualificationScoreThreshold = 50;

    @Builder.Default
    @Column(name = "auto_convert_on_approval", nullable = false)
    @JsonAlias("autoConvertApprovedQuotationToSalesOrder")
    private Boolean autoConvertOnApproval = true;

    @Builder.Default
    @Column(name = "tax_display_mode", nullable = false, length = 20)
    private String taxDisplayMode = "EXCLUSIVE";

    @Builder.Default
    @Column(name = "max_sales_rep_discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxSalesRepDiscountPct = new BigDecimal("10.00");

    @Builder.Default
    @Column(name = "stale_deal_threshold_days", nullable = false)
    private Integer staleDealThresholdDays = 7;

    @Builder.Default
    @Column(name = "require_closed_lost_reason", nullable = false)
    private Boolean requireClosedLostReason = true;

    @Builder.Default
    @Column(name = "hot_lead_score_threshold", nullable = false)
    private Integer hotLeadScoreThreshold = 75;

    @Builder.Default
    @Column(name = "follow_up_cadence_days", nullable = false)
    private Integer followUpCadenceDays = 3;

    @Builder.Default
    @Column(name = "duplicate_lead_handling", nullable = false, length = 30)
    private String duplicateLeadHandling = "MERGE_BY_CONTACT";

    @Builder.Default
    @Column(name = "default_lead_assignment_mode", nullable = false, length = 30)
    private String defaultLeadAssignmentMode = "ROUND_ROBIN_POOL";

    @Builder.Default
    @Column(name = "auto_create_opportunity_on_conversion", nullable = false)
    private Boolean autoCreateOpportunityOnConversion = true;

    @Builder.Default
    @Column(name = "auto_schedule_stage_follow_up_tasks", nullable = false)
    private Boolean autoScheduleStageFollowUpTasks = true;

    @Builder.Default
    @Column(name = "working_timezone", nullable = false, length = 64)
    private String workingTimezone = "Asia/Kolkata";

    @Builder.Default
    @Column(name = "notify_assignee_on_lead_or_task", nullable = false)
    private Boolean notifyAssigneeOnLeadOrTask = true;

    @Builder.Default
    @Column(name = "activity_reminder_minutes_before", nullable = false)
    private Integer activityReminderMinutesBefore = 30;
}
