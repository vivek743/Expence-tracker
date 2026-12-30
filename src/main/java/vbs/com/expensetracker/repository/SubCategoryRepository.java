package vbs.com.expensetracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vbs.com.expensetracker.entity.SubCategory;
import java.util.List;
import java.util.Optional;

public interface SubCategoryRepository extends JpaRepository<SubCategory, Integer> {
    // A subcategory belongs to whoever owns its parent category; there is no second owner to get out of sync.
    List<SubCategory> findAllByCategory_Owner_Id(Long ownerId);
    List<SubCategory> findAllByCategory_CategoryIdAndCategory_Owner_Id(Integer categoryId, Long ownerId);
    Optional<SubCategory> findBySubCategoryIdAndCategory_Owner_Id(Integer id, Long ownerId);
    boolean existsByCategory_CategoryId(Integer categoryId);
    boolean existsByCategory_CategoryIdAndSubCategoryName(Integer categoryId, String name);
    boolean existsByCategory_CategoryIdAndSubCategoryNameAndSubCategoryIdNot(Integer categoryId, String name, Integer id);
}
