package com.arca.expenditure.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 지출결의서 결재 이력. 승인/반려 발생 시마다 한 행 append.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "expenditure_approvals")
public class ExpenditureApproval extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expenditure_id", nullable = false)
    private Expenditure expenditure;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "approver_id", nullable = false)
    private User approver;

    @Column(name = "order_no", nullable = false)
    private Integer orderNo;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ApprovalAction action;

    @Column(length = 500)
    private String comment;

    @Column(name = "acted_at")
    private LocalDateTime actedAt;

    @Builder
    private ExpenditureApproval(Expenditure expenditure, User approver,
                                 Integer orderNo, ApprovalAction action,
                                 String comment, LocalDateTime actedAt) {
        this.expenditure = expenditure;
        this.approver = approver;
        this.orderNo = orderNo;
        this.action = action;
        this.comment = comment;
        this.actedAt = actedAt;
    }
}
