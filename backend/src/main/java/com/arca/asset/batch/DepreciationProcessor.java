package com.arca.asset.batch;

import com.arca.asset.domain.Asset;
import com.arca.asset.service.DepreciationCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.item.ItemProcessor;

/**
 * Asset 한 건을 받아 당월 상각액을 산출한다. 자산을 mutate하지 않음 — Writer가 통합 처리.
 * 잔액 0 인 경우 null 반환하지 않고 amount=0 으로 내려보내면 writer가 skip.
 */
@Slf4j
@RequiredArgsConstructor
public class DepreciationProcessor implements ItemProcessor<Asset, DepreciationResult> {

    private final DepreciationCalculator calculator;

    @Override
    public DepreciationResult process(Asset asset) {
        if (!asset.isDepreciationEligible()) {
            return new DepreciationResult(asset.getId(), 0L);
        }
        long amount = calculator.monthly(asset);
        log.debug("자산 {} ({}) 월 상각액: {}원", asset.getId(), asset.getName(), amount);
        return new DepreciationResult(asset.getId(), amount);
    }
}
