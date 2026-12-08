package com.mark2.hrms.payroll.entity;

import com.mark2.hrms.common.enums.SalaryComponentType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_item_components")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollItemComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "payroll_item_id", nullable = false)
    private UUID payrollItemId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "payroll_item_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private PayrollItem payrollItem;

    @Column(name = "salary_component_id")
    private UUID salaryComponentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "salary_component_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private SalaryComponent salaryComponent;

    @Column(name = "component_code", nullable = false, length = 40)
    private String componentCode;

    @Column(name = "component_name", nullable = false, length = 120)
    private String componentName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "component_type", nullable = false, columnDefinition = "salary_component_type_enum")
    private SalaryComponentType componentType;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}
