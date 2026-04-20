package com.arca.master.account.domain;

import com.arca.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * 계정과목 (자기참조 트리).
 * <ul>
 *   <li>{@code accountType} — 자산/부채/자본/수익/비용 중 하나</li>
 *   <li>{@code normalBalance} — 해당 계정의 "정상" 잔액 방향 (차변 정상 / 대변 정상)</li>
 *   <li>{@code isLeaf} — 리프 계정만 전표 입력 허용. 중분류/대분류는 집계 전용</li>
 * </ul>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Entity
@Table(name = "accounts")
public class Account extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "normal_balance", nullable = false, length = 10)
    private NormalBalance normalBalance;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Account parent;

    @Column(nullable = false)
    private Integer level;

    @Column(name = "is_leaf", nullable = false)
    private Boolean leaf;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status;
}
