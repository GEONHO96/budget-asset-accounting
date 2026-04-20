package com.arca.asset.batch;

/**
 * 감가상각 배치 프로세서 출력. ItemWriter가 이 레코드를 기반으로
 * {@code DepreciationEntry} + {@code Voucher} 를 생성하고 {@code Asset}을 업데이트.
 *
 * @param assetId 상각 대상 자산 id
 * @param amountMinor 당월 상각액 (0 인 경우 writer가 skip)
 */
public record DepreciationResult(Long assetId, Long amountMinor) {
    public boolean isZero() {
        return amountMinor == null || amountMinor == 0L;
    }
}
