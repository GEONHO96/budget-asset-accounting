package com.arca.asset.domain;

import com.arca.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "asset_disposals")
public class AssetDisposal extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @Column(name = "disposal_date", nullable = false)
    private LocalDate disposalDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "disposal_type", nullable = false, length = 20)
    private DisposalType disposalType;

    @Column(name = "disposal_amount_minor", nullable = false)
    private Long disposalAmountMinor;

    /** 처분손익 = disposal_amount − book_value. 양수 = 이익, 음수 = 손실. */
    @Column(name = "gain_loss_minor", nullable = false)
    private Long gainLossMinor;

    @Column(length = 500)
    private String reason;

    @Column(name = "posted_voucher_id")
    private Long postedVoucherId;

    @Builder
    private AssetDisposal(Asset asset, LocalDate disposalDate, DisposalType disposalType,
                           Long disposalAmountMinor, Long gainLossMinor, String reason,
                           Long postedVoucherId) {
        this.asset = asset;
        this.disposalDate = disposalDate;
        this.disposalType = disposalType;
        this.disposalAmountMinor = disposalAmountMinor;
        this.gainLossMinor = gainLossMinor;
        this.reason = reason;
        this.postedVoucherId = postedVoucherId;
    }

    public void linkVoucher(Long voucherId) {
        this.postedVoucherId = voucherId;
    }

    public boolean isGain() {
        return gainLossMinor > 0;
    }
}
