package com.arca.voucher.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.account.domain.Account;
import com.arca.master.department.domain.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 전표 라인 — 분개의 최소 단위. 차변 XOR 대변 (DB CHECK + 생성 시 검증).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "voucher_lines")
public class VoucherLine extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voucher_id", nullable = false)
    private Voucher voucher;

    @Column(name = "line_no", nullable = false)
    private Integer lineNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "debit_minor", nullable = false)
    private Long debitMinor;

    @Column(name = "credit_minor", nullable = false)
    private Long creditMinor;

    @Column(length = 500)
    private String description;

    @Builder
    private VoucherLine(Integer lineNo, Account account, Department department,
                        Long debitMinor, Long creditMinor, String description) {
        this.lineNo = lineNo;
        this.account = account;
        this.department = department;
        this.debitMinor = debitMinor != null ? debitMinor : 0L;
        this.creditMinor = creditMinor != null ? creditMinor : 0L;
        this.description = description;

        validateDebitXorCredit();
    }

    private void validateDebitXorCredit() {
        boolean debit = debitMinor > 0;
        boolean credit = creditMinor > 0;
        if (debit == credit) {
            throw new IllegalArgumentException(
                    "전표 라인은 차변·대변 중 정확히 한쪽만 금액을 가져야 합니다. (debit=%d, credit=%d)"
                            .formatted(debitMinor, creditMinor));
        }
    }

    void bindVoucher(Voucher voucher) {
        this.voucher = voucher;
    }

    public boolean isDebit() {
        return debitMinor > 0;
    }

    public long signedAmountMinor() {
        return isDebit() ? debitMinor : -creditMinor;
    }
}
