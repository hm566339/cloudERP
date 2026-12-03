package com.erp.auth_service.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(
    name = "system_role_template_permission",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_sys_role_tpl_perm", columnNames = {"system_role_template_id", "permission_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemRoleTemplatePermission {

    @Id
    @GeneratedValue(generator = "UUID")
    @Column(columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "system_role_template_id", nullable = false)
    private SystemRoleTemplate systemRoleTemplate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "permission_id", nullable = false)
    private FeaturePermission permission;
}
