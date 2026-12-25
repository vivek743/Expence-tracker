package vbs.com.expensetracker.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "category")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // Keep the existing SQL column name while using camelCase in Java.
    @Column(name = "category_id")
    private Integer categoryId;

    // Database constraints enforce non-null, unique names of at most 50 characters.
    // Blank names are rejected by service validation.
    @Column(name = "category_name", nullable = false, unique = true, length = 50)
    private String categoryName;

    public Category() {}

    public Category(String name) {
        this.categoryName = name;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer id) {
        this.categoryId = id;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String name) {
        this.categoryName = name;
    }
}
