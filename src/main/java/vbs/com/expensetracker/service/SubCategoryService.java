package vbs.com.expensetracker.service;

import org.springframework.stereotype.Service;
import vbs.com.expensetracker.exception.ResourceNotFoundException;
import vbs.com.expensetracker.dto.SubCategoryReq;
import vbs.com.expensetracker.dto.SubCategoryRes;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.SubCategoryRepository;

import java.util.List;

@Service
public class SubCategoryService {
    private final SubCategoryRepository subCategoryRepository;
    private final CategoryRepository categoryRepository;

    public SubCategoryService(SubCategoryRepository subCategoryRepository, CategoryRepository categoryRepository) {
        this.subCategoryRepository = subCategoryRepository;
        this.categoryRepository = categoryRepository;
    }

    public SubCategoryRes createSubcategory(SubCategoryReq subCategoryReq) {
        if(isValidSubcategoryRequest(subCategoryReq)){
            Category category = categoryRepository.findById(subCategoryReq.getCategoryId())
                    // A missing related category or subcategory is reported as 404.
                    .orElseThrow(() -> new ResourceNotFoundException("Category with ID " + subCategoryReq.getCategoryId() + " not found."));
            SubCategory subCategory = new SubCategory(subCategoryReq.getSubCategoryName().trim(), category);
            SubCategory savedSubCategory = subCategoryRepository.save(subCategory);
            return new SubCategoryRes(savedSubCategory.getSubCategoryId(), savedSubCategory.getSubCategoryName(), savedSubCategory.getCategory().getCategoryId(), savedSubCategory.getCategory().getCategoryName());
        }
        throw new IllegalArgumentException("Invalid subcategory request");
    }

    private boolean isValidSubcategoryRequest(SubCategoryReq subCategoryReq) {
        return subCategoryReq != null &&
                subCategoryReq.getSubCategoryName() != null &&
                !subCategoryReq.getSubCategoryName().trim().isEmpty() &&
                subCategoryReq.getSubCategoryName().length() <= 50 &&
                subCategoryReq.getCategoryId() != null;
    }

    public List<SubCategoryRes> getAllSubcategories() {
        return subCategoryRepository.findAll()
                .stream()
                .map(subCategory -> new SubCategoryRes(
                        subCategory.getSubCategoryId(),
                        subCategory.getSubCategoryName(),
                        subCategory.getCategory().getCategoryId(),
                        subCategory.getCategory().getCategoryName()))
                .toList();
    }

    public List<SubCategoryRes> getSubCategoriesByCategoryId(Integer categoryId) {
        return subCategoryRepository.findAllByCategory_CategoryId(categoryId).stream()
                .map(subCategory -> new SubCategoryRes(
                        subCategory.getSubCategoryId(),
                        subCategory.getSubCategoryName(),
                        subCategory.getCategory().getCategoryId(),
                        subCategory.getCategory().getCategoryName()))
                .toList();
    }

    public SubCategoryRes getSubcategoryById(Integer subCategoryId) {
        SubCategory subCategory= subCategoryRepository.findById(subCategoryId)
                // A missing related category or subcategory is reported as 404.
                .orElseThrow(() -> new ResourceNotFoundException("Subcategory with ID " + subCategoryId + " not found."));
        return new SubCategoryRes(
                subCategory.getSubCategoryId(),
                subCategory.getSubCategoryName(),
                subCategory.getCategory().getCategoryId(),
                subCategory.getCategory().getCategoryName()
        );
    }
}
