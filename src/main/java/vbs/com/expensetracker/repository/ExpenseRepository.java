package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vbs.com.expensetracker.entity.Expense;
import java.util.Optional;

// JpaSpecificationExecutor supports a dynamic WHERE clause plus database pagination.
public interface ExpenseRepository extends JpaRepository<Expense, Integer>, JpaSpecificationExecutor<Expense> {
    boolean existsByCategory_CategoryId(Integer categoryId);
    boolean existsBySubCategory_SubCategoryId(Integer subCategoryId);

    // Restrict access in the database query before an expense can be changed or deleted.
    Optional<Expense> findByIdAndOwner_Id(Integer id, Long ownerId);
}
