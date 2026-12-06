package com.erp.crm.modules.setting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Global SystemAdmin CRM onboarding defaults and starter automation templates.
 * Newly provisioned organizations inherit these values when initializing their tenant CRM settings.
 */
@Entity
@Table(name = "system_crm_default_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemCrmDefaultConfig {

    public static final String GLOBAL_KEY = "GLOBAL";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Builder.Default
    @Column(name = "config_key", nullable = false, unique = true, length = 50)
    private String configKey = GLOBAL_KEY;

    @Builder.Default
    @Column(name = "sla_first_response_hours", nullable = false)
    private Integer slaFirstResponseHours = 4;

    @Builder.Default
    @Column(name = "quotation_validity_days", nullable = false)
    private Integer quotationValidityDays = 30;

    @Builder.Default
    @Column(name = "lead_qualification_score_threshold", nullable = false)
    private Integer leadQualificationScoreThreshold = 50;

    @Builder.Default
    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency = "INR";

    @Builder.Default
    @Column(name = "auto_assign_leads", nullable = false)
    private Boolean autoAssignLeads = true;

    @Builder.Default
    @Column(name = "auto_convert_on_approval", nullable = false)
    private Boolean autoConvertOnApproval = true;

    @Builder.Default
    @Column(name = "enable_deduplication", nullable = false)
    private Boolean enableDeduplication = true;

    @Builder.Default
    @Column(name = "business_hours_start")
    private LocalTime businessHoursStart = LocalTime.of(9, 30);

    @Builder.Default
    @Column(name = "business_hours_end")
    private LocalTime businessHoursEnd = LocalTime.of(18, 30);

    @Builder.Default
    @Column(name = "working_days", length = 50)
    private String workingDays = "MON,TUE,WED,THU,FRI,SAT";

    @Column(name = "starter_templates_json", columnDefinition = "text")
    private String starterTemplatesJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by")
    private UUID updatedBy;
}
