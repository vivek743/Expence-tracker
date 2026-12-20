package vbs.com.Expence_Tracker.Entity;

import jakarta.persistence.*;

@Entity
@Table(name = "category")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer category_id;

    // Prevents empty names, duplicate names, and values longer than 100 characters in the database.
    @Column(name = "category_name", nullable = false, unique = true, length = 50)
    private String categoryName;

    public Category() {}

    public Category(String name) {
        this.categoryName = name;
    }

    public Integer getCategory_id() {
        return category_id;
    }

    public void setCategory_id(Integer id) {
        this.category_id = id;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String name) {
        this.categoryName = name;
    }
}
