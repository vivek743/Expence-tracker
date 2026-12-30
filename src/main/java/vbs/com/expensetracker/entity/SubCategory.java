package vbs.com.expensetracker.entity;

import jakarta.persistence.*;
import java.util.Locale;

@Entity
@Table(name = "subcategory", uniqueConstraints = @UniqueConstraint(
        name = "uk_subcategory_category_name", columnNames = {"category_id", "subcategory_name"}))
public class SubCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subcategory_id")
    private Integer subCategoryId;
    @Column(name = "subcategory_name", nullable = false)
    private String subCategoryName;
    @ManyToOne( optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    protected SubCategory() {}

    public SubCategory(String subCategoryName, Category category) {
        setSubCategoryName(subCategoryName);
        this.category = category;
    }

    // Ownership is inherited from category, so moving to another user's category is forbidden in the service.
    // Like category names, store one trimmed lowercase representation. The composite
    // database constraint can then reject duplicates, including concurrent requests.
    public void setSubCategoryName(String name) { this.subCategoryName = name.trim().toLowerCase(Locale.ROOT); }
    public void setCategory(Category category) { this.category = category; }

    public Integer getSubCategoryId() {
        return subCategoryId;
    }
    public String getSubCategoryName() {
        return subCategoryName;
    }
    public Category getCategory() {
        return category;
    }
}
