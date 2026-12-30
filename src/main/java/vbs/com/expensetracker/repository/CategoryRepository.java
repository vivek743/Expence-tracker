package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.Category;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Integer> {
    List<Category> findAllByOwner_Id(Long ownerId);
    Optional<Category> findByCategoryIdAndOwner_Id(Integer id, Long ownerId);
    boolean existsByOwner_IdAndCategoryName(Long ownerId, String categoryName);
    boolean existsByOwner_IdAndCategoryNameAndCategoryIdNot(Long ownerId, String categoryName, Integer id);
}
