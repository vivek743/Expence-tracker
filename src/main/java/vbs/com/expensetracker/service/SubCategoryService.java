package vbs.com.expensetracker.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.dto.SubCategoryReq;
import vbs.com.expensetracker.dto.SubCategoryRes;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.exception.*;
import vbs.com.expensetracker.repository.*;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class SubCategoryService {
    private final SubCategoryRepository subcategories;
    private final CategoryService categories;
    private final ExpenseRepository expenses;
    private final CurrentUserService currentUser;

    public SubCategoryService(SubCategoryRepository subcategories, CategoryService categories,
                              ExpenseRepository expenses, CurrentUserService currentUser) {
        this.subcategories = subcategories;
        this.categories = categories;
        this.expenses = expenses;
        this.currentUser = currentUser;
    }

    @Transactional
    public SubCategoryRes createSubcategory(SubCategoryReq request) {
        validate(request);
        var category = categories.requireOwnedCategory(request.getCategoryId());
        String name = normalizedName(request.getSubCategoryName());
        // Check only after verifying category ownership, so other accounts' names stay private.
        if (subcategories.existsByCategory_CategoryIdAndSubCategoryName(category.getCategoryId(), name)) {
            throw new DuplicateResourceException("Subcategory name already exists in this category.");
        }
        return response(subcategories.save(new SubCategory(name, category)));
    }

    public List<SubCategoryRes> getAllSubcategories() {
        return subcategories.findAllByCategory_Owner_Id(currentUser.requireUser().getId()).stream()
                .map(this::response).toList();
    }

    public List<SubCategoryRes> getSubCategoriesByCategoryId(Integer id) {
        categories.requireOwnedCategory(id);
        return subcategories.findAllByCategory_CategoryIdAndCategory_Owner_Id(id, currentUser.requireUser().getId())
                .stream().map(this::response).toList();
    }

    public SubCategoryRes getSubcategoryById(Integer id) { return response(requireOwnedSubcategory(id)); }

    public SubCategory requireOwnedSubcategory(Integer id) {
        return subcategories.findBySubCategoryIdAndCategory_Owner_Id(id, currentUser.requireUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Subcategory with ID " + id + " not found."));
    }

    @Transactional
    public SubCategoryRes updateSubcategory(Integer id, SubCategoryReq request) {
        SubCategory subcategory = requireOwnedSubcategory(id);
        validate(request);
        var category = categories.requireOwnedCategory(request.getCategoryId());
        String name = normalizedName(request.getSubCategoryName());
        // Exclude this record so saving its unchanged name succeeds. Also check the destination
        // category when moving a subcategory, to prevent creating a duplicate there.
        if (subcategories.existsByCategory_CategoryIdAndSubCategoryNameAndSubCategoryIdNot(category.getCategoryId(), name, id)) {
            throw new DuplicateResourceException("Subcategory name already exists in this category.");
        }
        // Expenses also store their category. Moving a used subcategory would make those links inconsistent.
        if (!category.getCategoryId().equals(subcategory.getCategory().getCategoryId())
                && expenses.existsBySubCategory_SubCategoryId(id)) {
            throw new ResourceConflictException("Subcategory is used by expenses. Move or remove those expenses first.");
        }
        subcategory.setSubCategoryName(name);
        subcategory.setCategory(category);
        return response(subcategory);
    }

    @Transactional
    public void deleteSubcategory(Integer id) {
        SubCategory subcategory = requireOwnedSubcategory(id);
        if (expenses.existsBySubCategory_SubCategoryId(id)) {
            throw new ResourceConflictException("Subcategory is used by expenses. Move or remove those expenses first.");
        }
        subcategories.delete(subcategory);
    }

    private void validate(SubCategoryReq request) {
        if (request == null || request.getCategoryId() == null || request.getSubCategoryName() == null
                || request.getSubCategoryName().trim().isEmpty() || request.getSubCategoryName().trim().length() > 50) {
            throw new IllegalArgumentException("Subcategory name must contain 1 to 50 characters and categoryId is required.");
        }
    }

    private String normalizedName(String name) {
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 50) {
            throw new IllegalArgumentException("Subcategory name must not exceed 50 characters.");
        }
        return normalized;
    }

    private SubCategoryRes response(SubCategory subcategory) {
        return new SubCategoryRes(subcategory.getSubCategoryId(), subcategory.getSubCategoryName(),
                subcategory.getCategory().getCategoryId(), subcategory.getCategory().getCategoryName());
    }
}
