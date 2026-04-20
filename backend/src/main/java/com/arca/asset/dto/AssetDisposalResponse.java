package com.arca.asset.dto;

import com.arca.asset.domain.AssetDisposal;
import com.arca.asset.domain.DisposalType;

import java.time.LocalDate;

public record AssetDisposalResponse(
        Long id,
        Long assetId,
        String assetNo,
        LocalDate disposalDate,
        DisposalType disposalType,
        Long disposalAmountMinor,
        Long gainLossMinor,
        boolean gain,
        String reason,
        Long postedVoucherId
) {
    public static AssetDisposalResponse from(AssetDisposal d) {
        return new AssetDisposalResponse(
                d.getId(),
                d.getAsset().getId(),
                d.getAsset().getAssetNo(),
                d.getDisposalDate(),
                d.getDisposalType(),
                d.getDisposalAmountMinor(),
                d.getGainLossMinor(),
                d.isGain(),
                d.getReason(),
                d.getPostedVoucherId()
        );
    }
}
