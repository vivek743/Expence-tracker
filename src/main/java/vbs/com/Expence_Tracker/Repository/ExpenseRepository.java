package vbs.com.Expence_Tracker.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.Expence_Tracker.Entity.Expense;

public interface ExpenseRepository extends JpaRepository<Expense, Integer> {

}
