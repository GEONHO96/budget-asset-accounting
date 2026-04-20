package com.arca.asset.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.department.domain.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 자산 aggregate root. 상각·처분 시 book_value 와 accumulated 가 일관되게 변화해야 하며,
 * book_value >= residual_value 가 DB CHECK 및 도메인 불변조건.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "assets")
public class Asset extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_no", nullable = false, unique = true, length = 30)
    private String assetNo;

    @Column(nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private AssetCategory category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(name = "acquisition_date", nullable = false)
    private LocalDate acquisitionDate;

    @Column(name = "acquisition_cost_minor", nullable = false)
    private Long acquisitionCostMinor;

    @Column(name = "residual_value_minor", nullable = false)
    private Long residualValueMinor;

    @Column(name = "useful_life_months", nullable = false)
    private Integer usefulLifeMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "depreciation_method", nullable = false, length = 20)
    private DepreciationMethod depreciationMethod;

    @Column(name = "accumulated_depreciation_minor", nullable = false)
    private Long accumulatedDepreciationMinor;

    @Column(name = "book_value_minor", nullable = false)
    private Long bookValueMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssetStatus status;

    @Column(name = "source_expenditure_id")
    private Long sourceExpenditureId;

    @Builder(access = AccessLevel.PRIVATE)
    private Asset(String assetNo, String name, AssetCategory category, Department department,
                  LocalDate acquisitionDate, Long acquisitionCostMinor, Long residualValueMinor,
                  Integer usefulLifeMonths, DepreciationMethod depreciationMethod,
                  Long sourceExpenditureId) {
        this.assetNo = assetNo;
        this.name = name;
        this.category = category;
        this.department = department;
        this.acquisitionDate = acquisitionDate;
        this.acquisitionCostMinor = acquisitionCostMinor;
        this.residualValueMinor = residualValueMinor != null ? residualValueMinor : 0L;
        this.usefulLifeMonths = usefulLifeMonths;
        this.depreciationMethod = depreciationMethod;
        this.accumulatedDepreciationMinor = 0L;
        this.bookValueMinor = acquisitionCostMinor;
        this.status = AssetStatus.ACTIVE;
        this.sourceExpenditureId = sourceExpenditureId;
    }

    public static Asset register(String assetNo, String name, AssetCategory category,
                                  Department department, LocalDate acquisitionDate,
                                  long acquisitionCost, long residualValue,
                                  int usefulLifeMonths, DepreciationMethod method,
                                  Long sourceExpenditureId) {
        if (acquisitionCost <= 0L) {
            throw new IllegalArgumentException("취득원가는 양수여야 합니다.");
        }
        if (residualValue < 0L || residualValue >= acquisitionCost) {
            throw new IllegalArgumentException("잔존가치는 [0, 취득원가) 범위여야 합니다.");
        }
        if (usefulLifeMonths <= 0) {
            throw new IllegalArgumentException("내용연수는 양수 개월이어야 합니다.");
        }
        return Asset.builder()
                .assetNo(assetNo)
                .name(name)
                .category(category)
                .department(department)
                .acquisitionDate(acquisitionDate)
                .acquisitionCostMinor(acquisitionCost)
                .residualValueMinor(residualValue)
                .usefulLifeMonths(usefulLifeMonths)
                .depreciationMethod(method)
                .sourceExpenditureId(sourceExpenditureId)
                .build();
    }

    public void assignAssetNo(String finalAssetNo) {
        if (this.assetNo != null && !this.assetNo.startsWith("AST-TBD-")) {
            throw new IllegalStateException("assetNo가 이미 확정되었습니다: " + assetNo);
        }
        this.assetNo = finalAssetNo;
    }

    // -------------------------------------------------------------------------
    // 감가상각
    // -------------------------------------------------------------------------

    /**
     * 월 감가상각 적용. accumulated += amount, bookValue -= amount.
     * bookValue 가 residualValue 까지 도달하면 FULLY_DEPRECIATED 로 전이.
     */
    public void applyDepreciation(long amountMinor) {
        if (status != AssetStatus.ACTIVE) {
            throw new IllegalStateException("ACTIVE 상태 자산만 상각 가능합니다: " + status);
        }
        if (amountMinor <= 0L) {
            throw new IllegalArgumentException("상각 금액은 양수여야 합니다.");
        }
        long remainingDepreciable = bookValueMinor - residualValueMinor;
        if (remainingDepreciable <= 0L) {
            throw new IllegalStateException("이미 잔존가치에 도달해 상각할 수 없습니다.");
        }
        long applied = Math.min(amountMinor, remainingDepreciable);
        this.accumulatedDepreciationMinor += applied;
        this.bookValueMinor -= applied;
        if (bookValueMinor.equals(residualValueMinor)) {
            this.status = AssetStatus.FULLY_DEPRECIATED;
        }
    }

    /** 더 이상 상각 대상이 아닌가. */
    public boolean isDepreciationEligible() {
        return status == AssetStatus.ACTIVE && bookValueMinor > residualValueMinor;
    }

    // -------------------------------------------------------------------------
    // 처분
    // -------------------------------------------------------------------------

    public void markDisposed() {
        if (status == AssetStatus.DISPOSED) {
            throw new IllegalStateException("이미 처분된 자산입니다.");
        }
        this.status = AssetStatus.DISPOSED;
    }
}
