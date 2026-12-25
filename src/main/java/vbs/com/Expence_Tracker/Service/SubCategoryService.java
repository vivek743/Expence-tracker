package vbs.com.Expence_Tracker.Service;

import org.springframework.stereotype.Service;
import vbs.com.Expence_Tracker.Exception.ResourceNotFoundException;
import vbs.com.Expence_Tracker.Dto.SubCategoryReq;
import vbs.com.Expence_Tracker.Dto.SubCategoryRes;
import vbs.com.Expence_Tracker.Entity.Category;
import vbs.com.Expence_Tracker.Entity.SubCategory;
import vbs.com.Expence_Tracker.Repository.CategoryRepository;
import vbs.com.Expence_Tracker.Repository.SubCategoryRepository;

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
            return new SubCategoryRes(savedSubCategory.getSubCategory_id(), savedSubCategory.getSubCategoryName(), savedSubCategory.getCategory().getCategory_id(), savedSubCategory.getCategory().getCategoryName());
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
                        subCategory.getSubCategory_id(),
                        subCategory.getSubCategoryName(),
                        subCategory.getCategory().getCategory_id(),
                        subCategory.getCategory().getCategoryName()))
                .toList();
    }

    public List<SubCategoryRes> getSubCategoriesByCategoryId(Integer categoryId) {
        return subCategoryRepository.findAllByCategory_CategoryId(categoryId).stream()
                .map(subCategory -> new SubCategoryRes(
                        subCategory.getSubCategory_id(),
                        subCategory.getSubCategoryName(),
                        subCategory.getCategory().getCategory_id(),
                        subCategory.getCategory().getCategoryName()))
                .toList();
    }

    public SubCategoryRes getSubcategoryById(Integer subCategoryId) {
        SubCategory subCategory= subCategoryRepository.findById(subCategoryId)
                // A missing related category or subcategory is reported as 404.
                .orElseThrow(() -> new ResourceNotFoundException("Subcategory with ID " + subCategoryId + " not found."));
        return new SubCategoryRes(
                subCategory.getSubCategory_id(),
                subCategory.getSubCategoryName(),
                subCategory.getCategory().getCategory_id(),
                subCategory.getCategory().getCategoryName()
        );
    }
}
