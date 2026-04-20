package com.arca.asset.service;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.AssetCategory;
import com.arca.asset.domain.AssetDisposal;
import com.arca.asset.domain.AssetStatus;
import com.arca.asset.domain.DepreciationMethod;
import com.arca.asset.domain.DisposalType;
import com.arca.asset.dto.AssetCreateRequest;
import com.arca.asset.dto.AssetDisposalRequest;
import com.arca.asset.dto.AssetDisposalResponse;
import com.arca.asset.dto.AssetResponse;
import com.arca.asset.repository.AssetCategoryRepository;
import com.arca.asset.repository.AssetDisposalRepository;
import com.arca.asset.repository.AssetRepository;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.master.account.domain.Account;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.repository.UserRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherLine;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AssetService {

    /** 처분 시 대금 수취·지급 기본 계정 — 보통예금. */
    private static final String CASH_ACCOUNT_CODE = "110200";
    /** 처분손실 계정. */
    private static final String DISPOSAL_LOSS_ACCOUNT_CODE = "530000";
    /** 처분이익 계정. */
    private static final String DISPOSAL_GAIN_ACCOUNT_CODE = "420100";

    private final AssetRepository assetRepository;
    private final AssetCategoryRepository categoryRepository;
    private final AssetDisposalRepository disposalRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;
    private final VoucherRepository voucherRepository;

    // -------------------------------------------------------------------------
    // 등록
    // -------------------------------------------------------------------------

    @Transactional
    public AssetResponse register(AssetCreateRequest req) {
        AssetCategory category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST,
                        "자산 분류를 찾을 수 없습니다: " + req.categoryId()));

        Department department = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));

        int lifeMonths = req.usefulLifeMonths() != null
                ? req.usefulLifeMonths() : category.getDefaultUsefulLifeMonths();
        DepreciationMethod method = req.depreciationMethod() != null
                ? req.depreciationMethod() : category.getDefaultDepreciationMethod();

        try {
            Asset asset = Asset.register(
                    "AST-TBD-" + System.nanoTime(),
                    req.name(), category, department,
                    req.acquisitionDate(),
                    req.acquisitionCostMinor(), req.residualValueMinor(),
                    lifeMonths, method, req.sourceExpenditureId());
            Asset saved = assetRepository.saveAndFlush(asset);
            saved.assignAssetNo("AST-%04d-%07d".formatted(
                    req.acquisitionDate().getYear(), saved.getId()));
            return AssetResponse.from(saved);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, ex.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // 조회
    // -------------------------------------------------------------------------

    public AssetResponse findById(Long id) {
        return AssetResponse.from(assetRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ASSET_NOT_FOUND)));
    }

    public List<AssetResponse> findByStatus(AssetStatus status) {
        var statusFilter = status != null ? status : AssetStatus.ACTIVE;
        return assetRepository.findByStatus(statusFilter)
                .stream().map(AssetResponse::from).toList();
    }

    // -------------------------------------------------------------------------
    // 처분
    // -------------------------------------------------------------------------

    @Transactional
    public AssetDisposalResponse dispose(Long assetId, AssetDisposalRequest req) {
        Asset asset = assetRepository.findById(assetId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ASSET_NOT_FOUND));

        if (asset.getStatus() == AssetStatus.DISPOSED) {
            throw new BusinessException(ErrorCode.ASSET_ALREADY_DISPOSED);
        }

        User poster = userRepository.findById(req.postedById())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(req.disposalDate().getYear(),
                        req.disposalDate().getMonthValue())
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }

        long bookValue = asset.getBookValueMinor();
        long accumulated = asset.getAccumulatedDepreciationMinor();
        long cost = asset.getAcquisitionCostMinor();
        long disposalAmount = req.disposalAmountMinor();
        long gainLoss = disposalAmount - bookValue; // +이익 / -손실

        // 전표 조립
        Voucher voucher = buildDisposalVoucher(asset, period, req.disposalDate(),
                cost, accumulated, disposalAmount, gainLoss, poster);
        Voucher savedVoucher = voucherRepository.saveAndFlush(voucher);
        savedVoucher.assignVoucherNo("VCH-%04d%02d-%07d".formatted(
                req.disposalDate().getYear(), req.disposalDate().getMonthValue(),
                savedVoucher.getId()));

        // 처분 기록
        AssetDisposal disposal = AssetDisposal.builder()
                .asset(asset)
                .disposalDate(req.disposalDate())
                .disposalType(req.disposalType())
                .disposalAmountMinor(disposalAmount)
                .gainLossMinor(gainLoss)
                .reason(req.reason())
                .postedVoucherId(savedVoucher.getId())
                .build();
        AssetDisposal savedDisposal = disposalRepository.save(disposal);

        asset.markDisposed();

        return AssetDisposalResponse.from(savedDisposal);
    }

    private Voucher buildDisposalVoucher(Asset asset, FiscalPeriod period,
                                          LocalDate disposalDate,
                                          long cost, long accumulated,
                                          long disposalAmount, long gainLoss,
                                          User poster) {
        Account assetAccount = asset.getCategory().getAssetAccount();
        Account accumulatedAccount = asset.getCategory().getAccumulatedDepreciationAccount();
        Account cashAccount = accountRepository.findByCode(CASH_ACCOUNT_CODE)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));

        List<VoucherLine> lines = new ArrayList<>();
        int lineNo = 1;

        // 차변: 현금/보통예금 (매각대금이 있을 때만)
        if (disposalAmount > 0) {
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++).account(cashAccount).department(asset.getDepartment())
                    .debitMinor(disposalAmount).creditMinor(0L)
                    .description("처분대금 수취").build());
        }
        // 차변: 감가상각누계액 (원장에서 제거)
        if (accumulated > 0) {
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++).account(accumulatedAccount).department(asset.getDepartment())
                    .debitMinor(accumulated).creditMinor(0L)
                    .description("감가상각누계액 제거").build());
        }
        // 처분손실이면 차변, 처분이익이면 대변
        if (gainLoss < 0) {
            Account lossAccount = accountRepository.findByCode(DISPOSAL_LOSS_ACCOUNT_CODE)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++).account(lossAccount).department(asset.getDepartment())
                    .debitMinor(-gainLoss).creditMinor(0L)
                    .description("처분손실").build());
        }
        // 대변: 자산 원본 계정 (장부에서 제거)
        lines.add(VoucherLine.builder()
                .lineNo(lineNo++).account(assetAccount).department(asset.getDepartment())
                .debitMinor(0L).creditMinor(cost)
                .description("자산 원가 제거").build());
        // 처분이익이면 대변
        if (gainLoss > 0) {
            Account gainAccount = accountRepository.findByCode(DISPOSAL_GAIN_ACCOUNT_CODE)
                    .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo).account(gainAccount).department(asset.getDepartment())
                    .debitMinor(0L).creditMinor(gainLoss)
                    .description("처분이익").build());
        }

        Voucher voucher;
        try {
            voucher = Voucher.draft(
                    "VCH-TBD-" + System.nanoTime(),
                    period, disposalDate,
                    VoucherSourceType.DISPOSAL, asset.getId(),
                    "자산 처분: %s (%s)".formatted(asset.getAssetNo(), asset.getName()),
                    lines);
        } catch (IllegalStateException ex) {
            throw new BusinessException(ErrorCode.VOUCHER_UNBALANCED, ex.getMessage());
        }
        voucher.post(poster);
        return voucher;
    }
}
