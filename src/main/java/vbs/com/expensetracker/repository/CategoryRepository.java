package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Integer> {
    // Spring Data derives this case-insensitive existence query from the property name.
    boolean existsByCategoryNameIgnoreCase(String name);
}
