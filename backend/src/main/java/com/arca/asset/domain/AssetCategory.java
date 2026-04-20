package com.arca.asset.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.account.domain.Account;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 자산 분류. 각 분류가 자신이 사용할 3종 계정(자산·감가상각비·감가상각누계액)을 소유.
 * 자산 등록·상각·처분 시 자동 분개에 사용됨.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "asset_categories")
public class AssetCategory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 20)
    private AssetType assetType;

    @Column(name = "default_useful_life_months", nullable = false)
    private Integer defaultUsefulLifeMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_depreciation_method", nullable = false, length = 20)
    private DepreciationMethod defaultDepreciationMethod;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_account_id", nullable = false)
    private Account assetAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "depreciation_expense_account_id", nullable = false)
    private Account depreciationExpenseAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "accumulated_depreciation_account_id", nullable = false)
    private Account accumulatedDepreciationAccount;
}
