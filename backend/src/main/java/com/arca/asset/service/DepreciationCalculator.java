package com.arca.asset.service;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.DepreciationMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * 감가상각 금액 계산기. 자산 상태를 변경하지 않고 "당월 상각액"을 반환한다.
 *
 * <p><b>정액법 (Straight-line)</b>
 * <pre>
 *   monthlyBase = (acquisitionCost − residualValue) / usefulLifeMonths  (정수 나눗셈)
 *   당월 상각액 = min(monthlyBase, bookValue − residualValue)
 * </pre>
 * 최종 달엔 나머지가 남아 monthlyBase보다 작을 수 있음. 이 경우 잔여 상각가능액
 * 을 전부 소진 → bookValue 가 정확히 residualValue 에 도달.
 *
 * <p><b>정률법 (Declining-balance)</b>
 * <pre>
 *   monthlyRate = 1 − (residualValue / cost)^(1/usefulLifeMonths)
 *   당월 상각액 = round(bookValue × monthlyRate)
 *               단, bookValue − residualValue 상한
 * </pre>
 * BigDecimal 로 계산 후 원 단위 반올림.
 */
@Component
public class DepreciationCalculator {

    private static final MathContext MC = new MathContext(20);

    /**
     * 해당 자산의 '당월' 감가상각액을 계산한다. 이미 FULLY_DEPRECIATED 거나 잔여 없음이면 0.
     * 자산 상태는 변경하지 않는다 — 호출자가 적용한다.
     */
    public long monthly(Asset asset) {
        long remaining = asset.getBookValueMinor() - asset.getResidualValueMinor();
        if (remaining <= 0L) return 0L;

        return switch (asset.getDepreciationMethod()) {
            case STRAIGHT_LINE -> straightLine(asset, remaining);
            case DECLINING_BALANCE -> decliningBalance(asset, remaining);
        };
    }

    private long straightLine(Asset asset, long remaining) {
        long depreciableBase = asset.getAcquisitionCostMinor() - asset.getResidualValueMinor();
        long monthlyBase = depreciableBase / asset.getUsefulLifeMonths();
        return Math.min(monthlyBase, remaining);
    }

    private long decliningBalance(Asset asset, long remaining) {
        BigDecimal cost = BigDecimal.valueOf(asset.getAcquisitionCostMinor());
        BigDecimal residual = BigDecimal.valueOf(Math.max(asset.getResidualValueMinor(), 1L)); // 0 방지
        BigDecimal ratio = residual.divide(cost, MC);

        // monthlyRate = 1 - ratio^(1/n)
        double exponent = 1.0 / asset.getUsefulLifeMonths();
        double rootDbl = Math.pow(ratio.doubleValue(), exponent);
        BigDecimal monthlyRate = BigDecimal.ONE.subtract(BigDecimal.valueOf(rootDbl), MC);

        BigDecimal monthly = BigDecimal.valueOf(asset.getBookValueMinor())
                .multiply(monthlyRate, MC)
                .setScale(0, RoundingMode.HALF_UP);

        long amount = monthly.longValueExact();
        return Math.min(amount, remaining);
    }

    /**
     * {@link DepreciationMethod} 를 기준으로 한 설명 문자열. 로그·테스트 편의용.
     */
    public String describe(DepreciationMethod method) {
        return switch (method) {
            case STRAIGHT_LINE -> "정액법";
            case DECLINING_BALANCE -> "정률법";
        };
    }
}
