package com.mark2.hrms.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@MappedSuperclass
public abstract class AuditableSoftDeleteEntity extends BaseTenantEntity {

    @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;

    @Override
    protected void onCreate() {
        super.onCreate();
        if (isDeleted == null) {
            isDeleted = false;
        }
    }
}
