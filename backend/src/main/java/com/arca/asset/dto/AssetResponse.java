package com.arca.asset.dto;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.AssetStatus;
import com.arca.asset.domain.DepreciationMethod;

import java.time.LocalDate;

public record AssetResponse(
        Long id,
        String assetNo,
        String name,
        Long categoryId,
        String categoryName,
        Long departmentId,
        String departmentName,
        LocalDate acquisitionDate,
        Long acquisitionCostMinor,
        Long residualValueMinor,
        Integer usefulLifeMonths,
        DepreciationMethod depreciationMethod,
        Long accumulatedDepreciationMinor,
        Long bookValueMinor,
        AssetStatus status,
        Long sourceExpenditureId
) {
    public static AssetResponse from(Asset a) {
        return new AssetResponse(
                a.getId(),
                a.getAssetNo(),
                a.getName(),
                a.getCategory().getId(),
                a.getCategory().getName(),
                a.getDepartment().getId(),
                a.getDepartment().getName(),
                a.getAcquisitionDate(),
                a.getAcquisitionCostMinor(),
                a.getResidualValueMinor(),
                a.getUsefulLifeMonths(),
                a.getDepreciationMethod(),
                a.getAccumulatedDepreciationMinor(),
                a.getBookValueMinor(),
                a.getStatus(),
                a.getSourceExpenditureId()
        );
    }
}
