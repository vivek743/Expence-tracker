package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vbs.com.expensetracker.entity.Expense;

// JpaSpecificationExecutor supports a dynamic WHERE clause plus database pagination.
public interface ExpenseRepository extends JpaRepository<Expense, Integer>, JpaSpecificationExecutor<Expense> {

}
