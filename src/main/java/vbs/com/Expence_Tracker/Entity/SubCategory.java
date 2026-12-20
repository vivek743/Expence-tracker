package vbs.com.Expence_Tracker.Entity;

import jakarta.persistence.*;

@Entity
@Table(name = "subcategory")
public class SubCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subcategory_id")
    private Integer SubCategory_id;
    @Column(name = "subcategory_name")
    private String SubCategoryName;
    @ManyToOne( optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    public SubCategory() {}

    public SubCategory(String subCategoryName, Category category) {
        this.SubCategoryName = subCategoryName;
        this.category = category;
    }

    public Integer getSubCategory_id() {
        return SubCategory_id;
    }
    public String getSubCategoryName() {
        return SubCategoryName;
    }
    public Category getCategory() {
        return category;
    }
}
