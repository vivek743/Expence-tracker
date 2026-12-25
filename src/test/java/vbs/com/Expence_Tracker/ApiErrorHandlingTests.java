package vbs.com.Expence_Tracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.Expence_Tracker.Entity.Category;
import vbs.com.Expence_Tracker.Entity.SubCategory;
import vbs.com.Expence_Tracker.Repository.CategoryRepository;
import vbs.com.Expence_Tracker.Repository.SubCategoryRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Exercise real controllers, advice, validation, services, and H2 persistence together.
// Each transaction rolls back so tests do not depend on execution order.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiErrorHandlingTests {
    @Autowired private MockMvc mvc;
    @Autowired private CategoryRepository categories;
    @Autowired private SubCategoryRepository subcategories;

    @Test
    void missingCategoryReturnsProblemDetail() throws Exception {
        mvc.perform(get("/api/categories/2147483647"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void missingExpenseUsesSharedHandler() throws Exception {
        mvc.perform(delete("/api/expenses/2147483647"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void duplicateCategoryReturnsConflict() throws Exception {
        categories.saveAndFlush(new Category("Food"));
        mvc.perform(post("/api/categories").param("name", " food "))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Category name already exists."));
    }

    @Test
    void invalidCategoryReturnsBadRequest() throws Exception {
        mvc.perform(post("/api/categories").param("name", "  "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void blankSubcategoryHasFieldValidationError() throws Exception {
        mvc.perform(post("/api/subcategories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"  \",\"categoryId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.subCategoryName").value("Subcategory name is required"));
    }

    @Test
    void validJsonCreatesSubcategory() throws Exception {
        Category category = categories.saveAndFlush(new Category("Travel"));
        mvc.perform(post("/api/subcategories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"Bus\",\"categoryId\":" + category.getCategory_id() + "}"))
                .andExpect(status().isCreated());
    }

    @Test
    void missingParentCategoryReturnsNotFound() throws Exception {
        mvc.perform(post("/api/subcategories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"Bus\",\"categoryId\":2147483647}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedJsonReturnsProblemDetail() throws Exception {
        mvc.perform(post("/api/subcategories").contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void mismatchedSubcategoryReturnsBadRequest() throws Exception {
        Category food = categories.saveAndFlush(new Category("Food"));
        Category travel = categories.saveAndFlush(new Category("Travel"));
        SubCategory bus = subcategories.saveAndFlush(new SubCategory("Bus", travel));
        mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":25.50,\"date\":\"2026-12-25\",\"paymentType\":\"CASH\","
                                + "\"categoryId\":" + food.getCategory_id()
                                + ",\"subCategoryId\":" + bus.getSubCategory_id() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid expense request"));
    }
}
