package com.arca.master.period.repository;

import com.arca.master.period.domain.FiscalPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FiscalPeriodRepository extends JpaRepository<FiscalPeriod, Long> {

    Optional<FiscalPeriod> findByFiscalYearAndPeriodMonth(Integer fiscalYear, Integer periodMonth);

    List<FiscalPeriod> findByFiscalYearOrderByPeriodMonthAsc(Integer fiscalYear);
}
