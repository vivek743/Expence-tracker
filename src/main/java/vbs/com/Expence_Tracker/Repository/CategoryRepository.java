package vbs.com.Expence_Tracker.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import vbs.com.Expence_Tracker.Entity.Category;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Integer> {
    // Spring Data generates a case-insensitive existence query from this method name.
    @Query("""
           select count(c) > 0
           from Category c
           where lower(c.categoryName) = lower(?1)
           """)
    boolean isNamePresent(String name);
}
