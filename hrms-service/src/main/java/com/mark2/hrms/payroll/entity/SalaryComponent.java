package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.entity.TenantBaseEntity;
import com.mark2.hrms.common.enums.SalaryComponentType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "salary_components")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalaryComponent extends TenantBaseEntity {

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "component_type", nullable = false, columnDefinition = "salary_component_type_enum")
    private SalaryComponentType componentType;

    @Column(name = "is_taxable", nullable = false)
    @Builder.Default
    private Boolean isTaxable = true;

    @Column(name = "is_pro_rata", nullable = false)
    @Builder.Default
    private Boolean isProRata = true;

    /** External ref -> account-main (chart_of_account.id) */
    @Column(name = "account_gl_code_id")
    private UUID accountGlCodeId;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
