package com.arca.asset.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.period.domain.FiscalPeriod;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 월별 감가상각 내역 (1개 자산 × 1개 월 = 1행). UNIQUE(asset_id, period_id)로 월 1회 보장.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "depreciation_entries")
public class DepreciationEntry extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private FiscalPeriod period;

    @Column(name = "depreciation_amount_minor", nullable = false)
    private Long depreciationAmountMinor;

    @Column(name = "accumulated_after_minor", nullable = false)
    private Long accumulatedAfterMinor;

    @Column(name = "book_value_after_minor", nullable = false)
    private Long bookValueAfterMinor;

    @Column(name = "posted_voucher_id")
    private Long postedVoucherId;

    @Builder
    private DepreciationEntry(Asset asset, FiscalPeriod period,
                              Long depreciationAmountMinor,
                              Long accumulatedAfterMinor,
                              Long bookValueAfterMinor,
                              Long postedVoucherId) {
        this.asset = asset;
        this.period = period;
        this.depreciationAmountMinor = depreciationAmountMinor;
        this.accumulatedAfterMinor = accumulatedAfterMinor;
        this.bookValueAfterMinor = bookValueAfterMinor;
        this.postedVoucherId = postedVoucherId;
    }

    public void linkVoucher(Long voucherId) {
        this.postedVoucherId = voucherId;
    }
}
