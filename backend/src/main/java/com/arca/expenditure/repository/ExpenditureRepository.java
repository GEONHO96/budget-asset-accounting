package com.arca.expenditure.repository;

import com.arca.expenditure.domain.Expenditure;
import com.arca.expenditure.domain.ExpenditureStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExpenditureRepository extends JpaRepository<Expenditure, Long> {

    long count();

    List<Expenditure> findByDrafterIdOrderBySubmittedAtDesc(Long drafterId);

    List<Expenditure> findByStatusOrderBySubmittedAtDesc(ExpenditureStatus status);

    List<Expenditure> findByDrafterIdAndStatusOrderBySubmittedAtDesc(Long drafterId, ExpenditureStatus status);
}
