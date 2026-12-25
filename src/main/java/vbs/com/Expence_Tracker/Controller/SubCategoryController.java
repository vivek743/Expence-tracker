package vbs.com.Expence_Tracker.Controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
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

    // Return 201 for creation; read endpoints return 200 with their response body.
    @PostMapping("/subcategories")
    public ResponseEntity<SubCategoryRes> createSubcategory(@Valid @RequestBody SubCategoryReq request) {
        return ResponseEntity.status(201).body(subCategoryService.createSubcategory(request));
    }

    @GetMapping("/subcategories")
    public ResponseEntity<List<SubCategoryRes>> getAllSubcategories() {
        return ResponseEntity.ok(subCategoryService.getAllSubcategories());
    }

    @GetMapping("/subcategories/by-category/{categoryId}")
    public ResponseEntity<List<SubCategoryRes>> getAllSubcategoriesByCategoryId(@PathVariable Integer categoryId) {
        return ResponseEntity.ok(subCategoryService.getSubCategoriesByCategoryId(categoryId));
    }

    @GetMapping("/subcategories/{subCategoryId}")
    public ResponseEntity<SubCategoryRes> getSubcategoryById(@PathVariable Integer subCategoryId) {
        return ResponseEntity.ok(subCategoryService.getSubcategoryById(subCategoryId));
    }


}
