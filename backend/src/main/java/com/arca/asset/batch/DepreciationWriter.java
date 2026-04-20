package com.arca.asset.batch;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.DepreciationEntry;
import com.arca.asset.repository.AssetRepository;
import com.arca.asset.repository.DepreciationEntryRepository;
import com.arca.common.config.AuditorConfig;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.repository.UserRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherLine;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 감가상각 배치 Writer.
 *
 * <p>chunk 내 모든 DepreciationResult에 대해:
 * <ol>
 *   <li>Asset 엔티티를 로드 → applyDepreciation(amount)</li>
 *   <li>DepreciationEntry row 생성 (asset_id, period_id, amount, 상각 후 상태)</li>
 *   <li>Voucher 생성 (차변: 감가상각비 / 대변: 감가상각누계액)</li>
 * </ol>
 *
 * <p>한 chunk = 한 트랜잭션 — 이 안에서 일부 자산이 실패하면 전체 chunk 롤백.
 */
@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class DepreciationWriter implements ItemWriter<DepreciationResult> {

    @Value("#{jobParameters['fiscalYear']}")
    private Long fiscalYear;

    @Value("#{jobParameters['periodMonth']}")
    private Long periodMonth;

    private final AssetRepository assetRepository;
    private final DepreciationEntryRepository depreciationEntryRepository;
    private final VoucherRepository voucherRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;
    private final UserRepository userRepository;

    @Override
    public void write(Chunk<? extends DepreciationResult> chunk) {
        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(fiscalYear.intValue(), periodMonth.intValue())
                .orElseThrow(() -> new IllegalStateException(
                        "회계기간을 찾을 수 없음: %d-%02d".formatted(fiscalYear, periodMonth)));
        if (period.isLocked()) {
            throw new IllegalStateException("LOCKED 기간에는 상각 배치를 수행할 수 없습니다.");
        }
        User system = userRepository.findById(AuditorConfig.SYSTEM_USER_ID)
                .orElseThrow(() -> new IllegalStateException("SYSTEM 사용자가 시드되어 있지 않습니다."));

        LocalDate voucherDate = period.getEndDate();

        for (DepreciationResult r : chunk) {
            if (r.isZero()) {
                log.debug("상각액 0 — skip (asset={})", r.assetId());
                continue;
            }
            processOne(r, period, voucherDate, system);
        }
    }

    private void processOne(DepreciationResult r, FiscalPeriod period,
                             LocalDate voucherDate, User system) {
        Asset asset = assetRepository.findById(r.assetId())
                .orElseThrow(() -> new IllegalStateException("자산을 찾을 수 없음: " + r.assetId()));

        long amount = r.amountMinor();
        asset.applyDepreciation(amount);

        // Voucher 생성
        List<VoucherLine> lines = List.of(
                VoucherLine.builder()
                        .lineNo(1)
                        .account(asset.getCategory().getDepreciationExpenseAccount())
                        .department(asset.getDepartment())
                        .debitMinor(amount).creditMinor(0L)
                        .description("%s 월 감가상각비".formatted(asset.getAssetNo()))
                        .build(),
                VoucherLine.builder()
                        .lineNo(2)
                        .account(asset.getCategory().getAccumulatedDepreciationAccount())
                        .department(asset.getDepartment())
                        .debitMinor(0L).creditMinor(amount)
                        .description("%s 감가상각누계액 증가".formatted(asset.getAssetNo()))
                        .build()
        );
        Voucher voucher = Voucher.draft(
                "VCH-TBD-" + System.nanoTime(),
                period, voucherDate,
                VoucherSourceType.DEPRECIATION, asset.getId(),
                "월 감가상각: %s".formatted(asset.getName()),
                lines);
        voucher.post(system);
        Voucher savedVoucher = voucherRepository.saveAndFlush(voucher);
        savedVoucher.assignVoucherNo("VCH-%04d%02d-%07d".formatted(
                voucherDate.getYear(), voucherDate.getMonthValue(), savedVoucher.getId()));

        DepreciationEntry entry = DepreciationEntry.builder()
                .asset(asset).period(period)
                .depreciationAmountMinor(amount)
                .accumulatedAfterMinor(asset.getAccumulatedDepreciationMinor())
                .bookValueAfterMinor(asset.getBookValueMinor())
                .postedVoucherId(savedVoucher.getId())
                .build();
        depreciationEntryRepository.save(entry);
    }
}
