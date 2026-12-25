package vbs.com.expensetracker.service;

import org.springframework.stereotype.Service;
import vbs.com.expensetracker.exception.ResourceNotFoundException;
import vbs.com.expensetracker.exception.DuplicateResourceException;
import vbs.com.expensetracker.dto.CategoryRes;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.repository.CategoryRepository;

import java.util.List;

// Marks this class as a Spring service so CategoryController can receive it through constructor injection.
@Service
public class CategoryService {
    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public CategoryRes createCategory(String name) {
        // Normalizing the name before validation prevents blank names and inconsistent duplicate names.
        String normalizedName = name == null ? "" : name.trim();

        // Separate invalid input (400) from a duplicate resource (409).
        if (normalizedName.isBlank() || normalizedName.length() > 50) {
            throw new IllegalArgumentException("Category name must contain 1 to 50 characters.");
        }
        if (categoryRepository.existsByCategoryNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("Category name already exists.");
        }
        Category category = categoryRepository.save(new Category(normalizedName));
        return new CategoryRes(category.getCategoryId(), category.getCategoryName());
    }

    public List<CategoryRes> getAllCategories() {
        return categoryRepository.findAll()
                .stream()
                .map(category -> new CategoryRes(category.getCategoryId(), category.getCategoryName()))
                .toList();
    }

    public CategoryRes getCategoryById(Integer id) {
        return categoryRepository.findById(id)
                .map(category -> new CategoryRes(category.getCategoryId(), category.getCategoryName()))
                // Report a missing record as 404 through the shared exception handler.
                .orElseThrow(() -> new ResourceNotFoundException("Category with ID " + id + " not found."));
    }

}
