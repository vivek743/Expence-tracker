package vbs.com.expensetracker.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.Locale;
import java.util.Objects;

@Entity
@Table(name = "category", uniqueConstraints = @UniqueConstraint(
        name = "uk_category_owner_name", columnNames = {"owner_id", "category_name"}))
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // Keep the existing SQL column name while using camelCase in Java.
    @Column(name = "category_id")
    private Integer categoryId;

    // Names may repeat across users; the owner/name constraint enforces uniqueness per user.
    // Blank names are rejected by service validation.
    @Column(name = "category_name", nullable = false, length = 50)
    private String categoryName;

    // Nullable only for unassigned legacy categories. New categories always require an owner.
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", updatable = false)
    private AppUser owner;

    protected Category() {}

    public Category(String name, AppUser owner) {
        this.owner = Objects.requireNonNull(owner, "New categories require an owner.");
        setCategoryName(name);
    }

    @JsonIgnore
    public AppUser getOwner() { return owner; }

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
        // Store the canonical name directly; no separate normalized-name column is needed.
        this.categoryName = name.trim().toLowerCase(Locale.ROOT);
    }
}
