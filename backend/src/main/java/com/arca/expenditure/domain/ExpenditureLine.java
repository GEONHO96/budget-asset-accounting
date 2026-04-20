package com.arca.expenditure.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.account.domain.Account;
import com.arca.master.department.domain.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 지출결의서 라인 — 분개의 차변 쪽 힌트(비용·자산 계정 + 금액).
 * 실제 전표 생성은 M5 단계에서 이 라인들을 기반으로 이뤄진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "expenditure_lines")
public class ExpenditureLine extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expenditure_id", nullable = false)
    private Expenditure expenditure;

    @Column(name = "line_no", nullable = false)
    private Integer lineNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "amount_minor", nullable = false)
    private Long amountMinor;

    @Column(length = 500)
    private String description;

    @Builder
    private ExpenditureLine(Integer lineNo, Account account, Department department,
                            Long amountMinor, String description) {
        this.lineNo = lineNo;
        this.account = account;
        this.department = department;
        this.amountMinor = amountMinor;
        this.description = description;
    }

    /** Expenditure 측에서 라인을 부착할 때 양방향 연관을 동기화. */
    void bindExpenditure(Expenditure expenditure) {
        this.expenditure = expenditure;
    }

    /**
     * 이 라인이 차감할 원가부서. 별도 지정이 없으면 결의서 헤더 부서를 따른다.
     */
    public Department effectiveDepartment() {
        return department != null ? department : expenditure.getDepartment();
    }
}
