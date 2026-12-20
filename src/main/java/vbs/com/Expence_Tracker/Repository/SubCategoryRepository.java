package vbs.com.Expence_Tracker.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vbs.com.Expence_Tracker.Entity.SubCategory;

import java.util.List;

public interface SubCategoryRepository extends JpaRepository<SubCategory, Integer> {
    @Query("SELECT s FROM SubCategory s WHERE s.category.category_id = :categoryId")
    List<SubCategory> findAllByCategory_CategoryId(Integer categoryId);;
}
