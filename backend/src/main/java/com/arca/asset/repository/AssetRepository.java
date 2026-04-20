package com.arca.asset.repository;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.AssetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    List<Asset> findByStatus(AssetStatus status);

    /**
     * 상각 배치용 — ACTIVE 자산 중 아직 해당 기간 상각이 없는 자산만 스트리밍.
     * 취득월 이후(또는 같은 달)부터 상각 대상. (월초 취득 = 당월부터 상각)
     */
    @Query("""
            SELECT a FROM Asset a
             WHERE a.status = com.arca.asset.domain.AssetStatus.ACTIVE
               AND a.acquisitionDate <= :periodEndDate
               AND NOT EXISTS (
                   SELECT 1 FROM DepreciationEntry d
                    WHERE d.asset = a AND d.period.id = :periodId)
             ORDER BY a.id ASC
            """)
    List<Asset> findDepreciableForPeriod(Long periodId, LocalDate periodEndDate);
}
