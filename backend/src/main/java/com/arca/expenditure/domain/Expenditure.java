package com.arca.expenditure.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.department.domain.Department;
import com.arca.master.user.domain.User;
import com.arca.master.vendor.domain.Vendor;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 지출결의서 (aggregate root). 라인들과 결재 이력을 소유.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "expenditures")
public class Expenditure extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doc_no", nullable = false, unique = true, length = 30)
    private String docNo;

    @Column(nullable = false, length = 200)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drafter_id", nullable = false)
    private User drafter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id")
    private Vendor vendor;

    @Column(name = "total_amount_minor", nullable = false)
    private Long totalAmountMinor;

    @Column(name = "payment_due_date")
    private LocalDate paymentDueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenditureStatus status;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** M5에서 전표 전기 완료 시 연결. 현재는 NULL. */
    @Column(name = "posted_voucher_id")
    private Long postedVoucherId;

    @OneToMany(mappedBy = "expenditure", cascade = CascadeType.ALL, orphanRemoval = true)
    private final List<ExpenditureLine> lines = new ArrayList<>();

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    @Builder(access = AccessLevel.PRIVATE)
    private Expenditure(String docNo, String title, Department department, User drafter,
                        Vendor vendor, LocalDate paymentDueDate) {
        this.docNo = docNo;
        this.title = title;
        this.department = department;
        this.drafter = drafter;
        this.vendor = vendor;
        this.paymentDueDate = paymentDueDate;
        this.status = ExpenditureStatus.DRAFT;
        this.totalAmountMinor = 0L;
    }

    public static Expenditure draft(String docNo, String title, Department department, User drafter,
                                     Vendor vendor, LocalDate paymentDueDate,
                                     List<ExpenditureLine> lines) {
        Expenditure e = Expenditure.builder()
                .docNo(docNo)
                .title(title)
                .department(department)
                .drafter(drafter)
                .vendor(vendor)
                .paymentDueDate(paymentDueDate)
                .build();
        lines.forEach(e::addLine);
        return e;
    }

    /**
     * 최초 저장으로 id가 발급된 뒤 doc_no를 확정한다.
     * 임시 placeholder(예: "EXP-TBD-...") 상태에서만 호출 가능.
     */
    public void assignDocNo(String finalDocNo) {
        if (this.docNo != null && !this.docNo.startsWith("EXP-TBD-")) {
            throw new IllegalStateException("docNo가 이미 확정되었습니다: " + this.docNo);
        }
        this.docNo = finalDocNo;
    }

    // -------------------------------------------------------------------------
    // Line management
    // -------------------------------------------------------------------------

    private void addLine(ExpenditureLine line) {
        line.bindExpenditure(this);
        this.lines.add(line);
        this.totalAmountMinor += line.getAmountMinor();
    }

    public List<ExpenditureLine> getLines() {
        return Collections.unmodifiableList(lines);
    }

    // -------------------------------------------------------------------------
    // State transitions
    // -------------------------------------------------------------------------

    public void submit() {
        if (status != ExpenditureStatus.DRAFT) {
            throw new IllegalStateException("DRAFT 상태에서만 상신 가능합니다. 현재: " + status);
        }
        this.status = ExpenditureStatus.PENDING;
        this.submittedAt = LocalDateTime.now();
    }

    public void approve() {
        if (status != ExpenditureStatus.PENDING) {
            throw new IllegalStateException("PENDING 상태에서만 승인 가능합니다. 현재: " + status);
        }
        this.status = ExpenditureStatus.APPROVED;
    }

    public void reject() {
        if (status != ExpenditureStatus.PENDING) {
            throw new IllegalStateException("PENDING 상태에서만 반려 가능합니다. 현재: " + status);
        }
        this.status = ExpenditureStatus.REJECTED;
    }

    /**
     * 취소. APPROVED에서 온 경우 선점 예산 복원이 별도로 필요하다 (서비스 레이어).
     * 이미 EXECUTED 된 결의서는 역분개 전표로만 취소 가능 (M5).
     */
    public void cancel() {
        if (status == ExpenditureStatus.EXECUTED) {
            throw new IllegalStateException("전기된 결의서는 역분개 전표로만 취소 가능합니다.");
        }
        if (status == ExpenditureStatus.CANCELED || status == ExpenditureStatus.REJECTED) {
            throw new IllegalStateException("이미 종결된 결의서입니다: " + status);
        }
        this.status = ExpenditureStatus.CANCELED;
    }

    /**
     * 전표 전기 완료. APPROVED → EXECUTED 로 전이하며 생성된 전표 id를 연결.
     */
    public void markExecuted(Long voucherId) {
        if (status != ExpenditureStatus.APPROVED) {
            throw new IllegalStateException("APPROVED 상태에서만 전기 가능합니다. 현재: " + status);
        }
        if (voucherId == null) {
            throw new IllegalArgumentException("voucherId is required");
        }
        this.status = ExpenditureStatus.EXECUTED;
        this.postedVoucherId = voucherId;
    }

    // -------------------------------------------------------------------------
    // Query helpers
    // -------------------------------------------------------------------------

    /** 이 결의서가 예산을 선점해둔 상태인가. */
    public boolean hasBudgetCommit() {
        return status == ExpenditureStatus.APPROVED;
    }

    /** 예산 기간 결정: paymentDueDate 우선, 없으면 오늘. */
    public LocalDate effectiveBudgetDate() {
        return paymentDueDate != null ? paymentDueDate : LocalDate.now();
    }
}
