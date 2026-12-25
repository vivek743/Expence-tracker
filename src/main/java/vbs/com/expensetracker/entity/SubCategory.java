package vbs.com.expensetracker.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "subcategory")
public class SubCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subcategory_id")
    private Integer subCategoryId;
    @Column(name = "subcategory_name")
    private String subCategoryName;
    @ManyToOne( optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    public SubCategory() {}

    public SubCategory(String subCategoryName, Category category) {
        this.subCategoryName = subCategoryName;
        this.category = category;
    }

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
