package vbs.com.Expence_Tracker.Controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vbs.com.Expence_Tracker.Dto.CategoryRes;
import vbs.com.Expence_Tracker.Service.CategoryService;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CategoryController {
    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // POST /category/name?name=Food is clearer than expecting a path variable that was not declared.
    @PostMapping("/categories")
    public CategoryRes createCategory(@RequestParam String name) {
        return categoryService.execute(name);
    }

    @GetMapping("/categories")
    public List<CategoryRes> getAllCategories() {
        return categoryService.getAllCategories();
    }

    @GetMapping("/categories/{id}")
    public CategoryRes getCategoryById(@PathVariable Integer id) {
        return categoryService.getCategoryById(id);
    }

    // Invalid input is a client error, so it should return HTTP 400 with a useful message.
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleInvalidCategory(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
