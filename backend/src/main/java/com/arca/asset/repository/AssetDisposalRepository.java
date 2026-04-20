package com.arca.asset.repository;

import com.arca.asset.domain.AssetDisposal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssetDisposalRepository extends JpaRepository<AssetDisposal, Long> {
    Optional<AssetDisposal> findByAssetId(Long assetId);
}
