package com.erp.workflow.automation.entity;

import com.erp.workflow.automation.enums.AutomationTriggerType;
import com.erp.workflow.automation.enums.AutomationWorkflowStatus;
import com.erp.workflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "automation_workflow", uniqueConstraints = {
    @UniqueConstraint(name = "uq_auto_wf_company_name", columnNames = {"company_id", "name"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationWorkflow extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private AutomationWorkflowStatus status = AutomationWorkflowStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 50)
    @Builder.Default
    private AutomationTriggerType triggerType = AutomationTriggerType.MANUAL;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "trigger_config", columnDefinition = "jsonb")
    private String triggerConfig;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "draft_graph", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private String draftGraph = "{\"nodes\":[],\"edges\":[]}";

    @Column(name = "published_version")
    private Integer publishedVersion;

    @Column(name = "is_system_template", nullable = false)
    @Builder.Default
    private boolean isSystemTemplate = false;

    @Column(name = "template_key", length = 128)
    private String templateKey;

    @Column(name = "source_template_id")
    private UUID sourceTemplateId;

    @Column(name = "folder_name", length = 100)
    private String folderName;

    @Column(name = "folder_id")
    private UUID folderId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
