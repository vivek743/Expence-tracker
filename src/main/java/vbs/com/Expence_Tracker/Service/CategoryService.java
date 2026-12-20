package vbs.com.Expence_Tracker.Service;

import org.springframework.stereotype.Service;
import vbs.com.Expence_Tracker.Dto.CategoryRes;
import vbs.com.Expence_Tracker.Entity.Category;
import vbs.com.Expence_Tracker.Repository.CategoryRepository;

import java.util.List;

// Marks this class as a Spring service so CategoryController can receive it through constructor injection.
@Service
public class CategoryService {
    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public CategoryRes execute(String name) {
        // Normalizing the name before validation prevents blank names and inconsistent duplicate names.
        String normalizedName = name == null ? "" : name.trim();

        if (isValidName(normalizedName)) {
            Category category = new Category(normalizedName);
            return new CategoryRes(categoryRepository.save(category).getCategory_id(), category.getCategoryName());
        }

        throw new IllegalArgumentException("Category name is invalid or already exists.");
    }

    public List<CategoryRes> getAllCategories() {
        return categoryRepository.findAll()
                .stream()
                .map(category -> new CategoryRes(category.getCategory_id(), category.getCategoryName()))
                .toList();
    }

    public CategoryRes getCategoryById(Integer id) {
        return categoryRepository.findById(id)
                .map(category -> new CategoryRes(category.getCategory_id(), category.getCategoryName()))
                .orElseThrow(() -> new IllegalArgumentException("Category with ID " + id + " not found."));
    }

    private boolean isValidName(String name) {
        // A name must be non-empty, within the database limit, and not already exist (case-insensitively).
        return !name.isBlank() && name.length() <= 50
                && !categoryRepository.isNamePresent(name);
    }
}
