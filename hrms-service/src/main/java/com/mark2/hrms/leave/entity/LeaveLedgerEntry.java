package com.mark2.hrms.leave.entity;

import com.mark2.hrms.common.enums.LeaveLedgerTxType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "leave_ledger_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "leave_balance_id", nullable = false)
    private UUID leaveBalanceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "leave_balance_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private LeaveBalance leaveBalance;

    @Column(name = "leave_application_id")
    private UUID leaveApplicationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
        @JoinColumn(name = "company_id", referencedColumnName = "company_id", insertable = false, updatable = false),
        @JoinColumn(name = "leave_application_id", referencedColumnName = "id", insertable = false, updatable = false)
    })
    private LeaveApplication leaveApplication;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "tx_type", nullable = false, columnDefinition = "leave_ledger_tx_type_enum")
    private LeaveLedgerTxType txType;

    @Column(name = "tx_date", nullable = false)
    private LocalDate txDate;

    @Column(name = "days_delta", nullable = false, precision = 6, scale = 2)
    private BigDecimal daysDelta;

    @Column(name = "balance_after", nullable = false, precision = 6, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "reason", nullable = false, length = 200)
    private String reason;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}
