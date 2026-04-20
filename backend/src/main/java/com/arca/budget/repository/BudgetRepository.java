package com.arca.budget.repository;

import com.arca.budget.domain.Budget;
import com.arca.master.account.domain.Account;
import com.arca.master.department.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    Optional<Budget> findByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
            Integer fiscalYear, Integer periodMonth, Department department, Account account);

    boolean existsByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
            Integer fiscalYear, Integer periodMonth, Department department, Account account);

    List<Budget> findByFiscalYearAndPeriodMonth(Integer fiscalYear, Integer periodMonth);

    List<Budget> findByFiscalYearAndDepartmentId(Integer fiscalYear, Long departmentId);
}
