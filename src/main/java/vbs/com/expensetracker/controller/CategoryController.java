package vbs.com.expensetracker.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vbs.com.expensetracker.dto.CategoryRes;
import vbs.com.expensetracker.service.CategoryService;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CategoryController {
    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // Controllers choose HTTP status codes; services return application data.
    @PostMapping("/categories")
    public ResponseEntity<CategoryRes> createCategory(@RequestParam String name) {
        return ResponseEntity.status(201).body(categoryService.createCategory(name));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryRes>> getAllCategories() {
        return ResponseEntity.ok(categoryService.getAllCategories());
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<CategoryRes> getCategoryById(@PathVariable Integer id) {
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

}
