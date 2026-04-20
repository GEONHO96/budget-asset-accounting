package com.arca.voucher.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 전표 aggregate root. 라인 총합의 차·대변 일치는 저장 직전 검증되고,
 * DB CHECK 제약이 마지막 방어선.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "vouchers")
public class Voucher extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "voucher_no", nullable = false, unique = true, length = 30)
    private String voucherNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private FiscalPeriod period;

    @Column(name = "voucher_date", nullable = false)
    private LocalDate voucherDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private VoucherSourceType sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(length = 500)
    private String description;

    @Column(name = "total_debit_minor", nullable = false)
    private Long totalDebitMinor;

    @Column(name = "total_credit_minor", nullable = false)
    private Long totalCreditMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VoucherStatus status;

    @Column(name = "posted_at")
    private LocalDateTime postedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "posted_by")
    private User postedBy;

    /** 이 전표가 역분개인 경우 원본 전표 id. */
    @Column(name = "reverses_voucher_id")
    private Long reversesVoucherId;

    /** 이 전표가 역분개 당한 경우 역분개 전표 id. */
    @Column(name = "reversed_by_voucher_id")
    private Long reversedByVoucherId;

    @OneToMany(mappedBy = "voucher", cascade = CascadeType.ALL, orphanRemoval = true)
    private final List<VoucherLine> lines = new ArrayList<>();

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    @Builder(access = AccessLevel.PRIVATE)
    private Voucher(String voucherNo, FiscalPeriod period, LocalDate voucherDate,
                    VoucherSourceType sourceType, Long sourceId, String description) {
        this.voucherNo = voucherNo;
        this.period = period;
        this.voucherDate = voucherDate;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.description = description;
        this.status = VoucherStatus.DRAFT;
        this.totalDebitMinor = 0L;
        this.totalCreditMinor = 0L;
    }

    public static Voucher draft(String voucherNo, FiscalPeriod period, LocalDate voucherDate,
                                 VoucherSourceType sourceType, Long sourceId, String description,
                                 List<VoucherLine> lines) {
        Voucher v = Voucher.builder()
                .voucherNo(voucherNo)
                .period(period)
                .voucherDate(voucherDate)
                .sourceType(sourceType)
                .sourceId(sourceId)
                .description(description)
                .build();
        lines.forEach(v::addLine);
        v.validateBalanced();
        return v;
    }

    // -------------------------------------------------------------------------
    // Line management
    // -------------------------------------------------------------------------

    private void addLine(VoucherLine line) {
        line.bindVoucher(this);
        line.getClass();  // ensure not null
        this.lines.add(line);
        this.totalDebitMinor += line.getDebitMinor();
        this.totalCreditMinor += line.getCreditMinor();
    }

    public List<VoucherLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    /** 차변 합계 == 대변 합계 — 복식부기의 헌법. */
    public void validateBalanced() {
        if (!totalDebitMinor.equals(totalCreditMinor)) {
            throw new IllegalStateException(
                    "전표 차·대변 합계가 일치하지 않습니다. debit=%d, credit=%d, diff=%d"
                            .formatted(totalDebitMinor, totalCreditMinor,
                                    totalDebitMinor - totalCreditMinor));
        }
        if (totalDebitMinor == 0L) {
            throw new IllegalStateException("전표 금액이 0입니다.");
        }
    }

    // -------------------------------------------------------------------------
    // State transitions
    // -------------------------------------------------------------------------

    public void post(User postedBy) {
        if (status != VoucherStatus.DRAFT) {
            throw new IllegalStateException("DRAFT 상태에서만 전기 가능합니다. 현재: " + status);
        }
        if (!period.isOpen()) {
            throw new IllegalStateException(
                    "OPEN 상태 기간에만 전기 가능합니다. 현재 기간 상태: " + period.getStatus());
        }
        validateBalanced();
        this.status = VoucherStatus.POSTED;
        this.postedAt = LocalDateTime.now();
        this.postedBy = postedBy;
    }

    /**
     * 연결산 전용 전기. 월마감이 완료된 CLOSED 기간에 대해 수익·비용 상쇄와
     * 이익잉여금 대체 분개를 남긴다. {@link #post} 와 달리 OPEN 체크를 우회하되,
     * source_type = CLOSING 인 경우로만 제한하여 오남용을 방지.
     */
    public void postAsClosing(User postedBy) {
        if (status != VoucherStatus.DRAFT) {
            throw new IllegalStateException("DRAFT 상태에서만 전기 가능합니다. 현재: " + status);
        }
        if (sourceType != VoucherSourceType.CLOSING) {
            throw new IllegalStateException(
                    "postAsClosing 은 sourceType=CLOSING 전표에만 사용 가능합니다: " + sourceType);
        }
        if (period.isLocked()) {
            throw new IllegalStateException("LOCKED 기간에는 결산 전표 전기도 불가합니다.");
        }
        validateBalanced();
        this.status = VoucherStatus.POSTED;
        this.postedAt = LocalDateTime.now();
        this.postedBy = postedBy;
    }

    public void markReversedBy(Voucher counter) {
        if (status != VoucherStatus.POSTED) {
            throw new IllegalStateException("POSTED 전표만 역분개 가능합니다. 현재: " + status);
        }
        this.status = VoucherStatus.REVERSED;
        this.reversedByVoucherId = counter.getId();
    }

    /** 이 전표가 특정 전표의 역분개임을 표시. 생성 직후 1회만 호출. */
    public void markAsReversalOf(Long originalVoucherId) {
        if (this.reversesVoucherId != null) {
            throw new IllegalStateException("이미 역분개 대상이 지정되었습니다: " + reversesVoucherId);
        }
        this.reversesVoucherId = originalVoucherId;
    }

    public void assignVoucherNo(String finalNo) {
        if (voucherNo != null && !voucherNo.startsWith("VCH-TBD-")) {
            throw new IllegalStateException("voucherNo가 이미 확정되었습니다: " + voucherNo);
        }
        this.voucherNo = finalNo;
    }
}
