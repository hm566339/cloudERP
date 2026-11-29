package com.erp.workflow.automation.entity;

import com.erp.workflow.automation.enums.AutomationCredentialType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "automation_credential_ref", uniqueConstraints = {
    @UniqueConstraint(name = "uq_auto_cred_company_name", columnNames = {"company_id", "credential_name"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationCredentialRef {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "credential_name", nullable = false, length = 255)
    private String credentialName;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, length = 50)
    private AutomationCredentialType credentialType;

    @Column(name = "key_reference", nullable = false, length = 255)
    private String keyReference; // Reference identifier/alias only, NEVER plaintext secrets

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}
