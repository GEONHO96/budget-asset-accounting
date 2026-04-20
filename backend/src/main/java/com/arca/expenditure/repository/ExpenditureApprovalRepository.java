package com.arca.expenditure.repository;

import com.arca.expenditure.domain.ExpenditureApproval;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExpenditureApprovalRepository extends JpaRepository<ExpenditureApproval, Long> {

    List<ExpenditureApproval> findByExpenditureIdOrderByOrderNoAsc(Long expenditureId);

    long countByExpenditureId(Long expenditureId);
}
