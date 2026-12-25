package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.Expense;

public interface ExpenseRepository extends JpaRepository<Expense, Integer> {

}
