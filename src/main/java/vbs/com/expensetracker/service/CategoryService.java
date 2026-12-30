package vbs.com.expensetracker.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.dto.CategoryRes;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.exception.*;
import vbs.com.expensetracker.repository.*;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryRepository categories;
    private final SubCategoryRepository subcategories;
    private final ExpenseRepository expenses;
    private final CurrentUserService currentUser;

    public CategoryService(CategoryRepository categories, SubCategoryRepository subcategories,
                           ExpenseRepository expenses, CurrentUserService currentUser) {
        this.categories = categories;
        this.subcategories = subcategories;
        this.expenses = expenses;
        this.currentUser = currentUser;
    }

    @Transactional
    public CategoryRes createCategory(String name) {
        var owner = currentUser.requireUser();
        String normalized = validName(name);
        if (categories.existsByOwner_IdAndCategoryName(owner.getId(), normalized)) {
            throw new DuplicateResourceException("Category name already exists.");
        }
        return response(categories.save(new Category(normalized, owner)));
    }

    public List<CategoryRes> getAllCategories() {
        return categories.findAllByOwner_Id(currentUser.requireUser().getId()).stream().map(this::response).toList();
    }

    public CategoryRes getCategoryById(Integer id) { return response(requireOwnedCategory(id)); }

    // Reuse this lookup for subcategories and expenses so every relationship is owner-checked.
    public Category requireOwnedCategory(Integer id) {
        if (id == null) throw new IllegalArgumentException("Category ID is required.");
        return categories.findByCategoryIdAndOwner_Id(id, currentUser.requireUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Category with ID " + id + " not found."));
    }

    @Transactional
    public CategoryRes updateCategory(Integer id, String name) {
        Category category = requireOwnedCategory(id);
        String normalized = validName(name);
        if (categories.existsByOwner_IdAndCategoryNameAndCategoryIdNot(
                category.getOwner().getId(), normalized, id)) {
            throw new DuplicateResourceException("Category name already exists.");
        }
        category.setCategoryName(normalized);
        return response(category);
    }

    @Transactional
    public void deleteCategory(Integer id) {
        Category category = requireOwnedCategory(id);
        // Never cascade-delete financial history. Move/delete dependent records first.
        if (expenses.existsByCategory_CategoryId(id) || subcategories.existsByCategory_CategoryId(id)) {
            throw new ResourceConflictException("Category is in use. Remove or move its expenses and subcategories first.");
        }
        categories.delete(category);
    }

    private String validName(String name) {
        String normalized = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        if (normalized.isBlank() || normalized.length() > 50) {
            throw new IllegalArgumentException("Category name must contain 1 to 50 characters.");
        }
        return normalized;
    }

    private CategoryRes response(Category category) {
        return new CategoryRes(category.getCategoryId(), category.getCategoryName());
    }
}
