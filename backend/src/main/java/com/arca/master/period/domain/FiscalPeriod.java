package com.arca.master.period.domain;

import com.arca.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 회계기간. {@code status = LOCKED} 인 기간을 참조하는 전표 생성·변경은 금지.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Entity
@Table(name = "fiscal_periods")
public class FiscalPeriod extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fiscal_year", nullable = false)
    private Integer fiscalYear;

    @Column(name = "period_month", nullable = false)
    private Integer periodMonth;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PeriodStatus status;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    public boolean isOpen() {
        return status == PeriodStatus.OPEN;
    }

    public boolean isLocked() {
        return status == PeriodStatus.LOCKED;
    }

    public boolean isClosed() {
        return status == PeriodStatus.CLOSED;
    }

    /** 월마감 전이. OPEN에서만 가능. */
    public void close() {
        if (status != PeriodStatus.OPEN) {
            throw new IllegalStateException("OPEN 상태 기간만 마감할 수 있습니다. 현재: " + status);
        }
        this.status = PeriodStatus.CLOSED;
        this.closedAt = LocalDateTime.now();
    }

    /** 연결산 후 최종 락. CLOSED에서만 가능. */
    public void lock() {
        if (status != PeriodStatus.CLOSED) {
            throw new IllegalStateException("CLOSED 상태 기간만 락할 수 있습니다. 현재: " + status);
        }
        this.status = PeriodStatus.LOCKED;
        this.lockedAt = LocalDateTime.now();
    }
}
