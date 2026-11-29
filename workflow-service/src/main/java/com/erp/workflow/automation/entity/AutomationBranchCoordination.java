package com.erp.workflow.automation.entity;

import com.erp.workflow.automation.enums.BranchCoordinationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "automation_branch_coordination", uniqueConstraints = {
    @UniqueConstraint(name = "uq_auto_branch_coord", columnNames = {"execution_id", "join_node_id"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationBranchCoordination {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_id", nullable = false)
    private AutomationExecution execution;

    @Column(name = "join_node_id", nullable = false, length = 100)
    private String joinNodeId;

    @Column(name = "expected_branches", nullable = false)
    private Integer expectedBranches;

    @Column(name = "completed_branches", nullable = false)
    @Builder.Default
    private Integer completedBranches = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private BranchCoordinationStatus status = BranchCoordinationStatus.WAITING;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "branch_outputs", columnDefinition = "jsonb")
    @Builder.Default
    private String branchOutputs = "{}";

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
