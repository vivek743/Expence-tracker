package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.SubCategory;

import java.util.List;

public interface SubCategoryRepository extends JpaRepository<SubCategory, Integer> {
    // Follow category.categoryId using Java property names; SQL column names stay unchanged.
    List<SubCategory> findAllByCategory_CategoryId(Integer categoryId);
}
