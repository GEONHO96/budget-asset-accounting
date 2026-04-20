package com.arca.asset.repository;

import com.arca.asset.domain.DepreciationEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepreciationEntryRepository extends JpaRepository<DepreciationEntry, Long> {

    Optional<DepreciationEntry> findByAssetIdAndPeriodId(Long assetId, Long periodId);

    List<DepreciationEntry> findByPeriodId(Long periodId);

    long countByPeriodId(Long periodId);
}
