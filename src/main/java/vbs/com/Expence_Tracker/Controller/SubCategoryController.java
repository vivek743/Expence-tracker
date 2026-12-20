package vbs.com.Expence_Tracker.Controller;

import org.springframework.web.bind.annotation.*;
import vbs.com.Expence_Tracker.Dto.SubCategoryReq;
import vbs.com.Expence_Tracker.Dto.SubCategoryRes;
import vbs.com.Expence_Tracker.Service.SubCategoryService;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SubCategoryController {
    private final SubCategoryService subCategoryService;

    public SubCategoryController(SubCategoryService subCategoryService) {
        this.subCategoryService = subCategoryService;
    }

    @PostMapping("/subcategories")
    public SubCategoryRes createSubcategory(SubCategoryReq subCategoryReq) {
        return subCategoryService.createSubcategory(subCategoryReq);
    }

    @GetMapping("/subcategories")
    public List<SubCategoryRes> getAllSubcategories() {
        return subCategoryService.getAllSubcategories();
    }

    @GetMapping("/subcategories/by-category/{categoryId}")
    public List<SubCategoryRes> getAllSubcategoriesByCategoryId(@PathVariable Integer categoryId) {
        return subCategoryService.getSubCategoriesByCategoryId(categoryId);
    }

    @GetMapping("/subcategories/{subCategoryId}")
    public SubCategoryRes getSubcategoryById(@PathVariable Integer subCategoryId) {
        return subCategoryService.getSubcategoryById(subCategoryId);
    }


}
