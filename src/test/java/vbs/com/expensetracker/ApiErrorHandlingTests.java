package vbs.com.expensetracker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.repository.AppUserRepository;
import org.springframework.security.test.context.support.WithMockUser;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vbs.com.expensetracker.repository.ExpenseRepository;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.SubCategoryRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Exercise real controllers, advice, validation, services, and H2 persistence together.
// Each transaction rolls back so tests do not depend on execution order.
@SpringBootTest
@AutoConfigureMockMvc
// Existing API behavior is tested as an authenticated caller; auth itself has separate tests.
@WithMockUser(username = "owner@example.com")
@Transactional
class ApiErrorHandlingTests {
    @Autowired private AppUserRepository users;
    @Autowired private MockMvc mvc;
    @Autowired private CategoryRepository categories;
    @Autowired private SubCategoryRepository subcategories;
    @Autowired private ExpenseRepository expenses;

    @BeforeEach
    void seedUser() {
        users.save(new AppUser("Owner", "owner@example.com", "unused-test-hash"));
    }

    @Test
    void missingCategoryReturnsProblemDetail() throws Exception {
        mvc.perform(get("/api/categories/2147483647"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deletingMissingExpenseReturnsNotFound() throws Exception {
        mvc.perform(delete("/api/expenses/2147483647").with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void duplicateCategoryReturnsConflict() throws Exception {
        categories.saveAndFlush(new Category("Food", users.findByEmail("owner@example.com").orElseThrow()));
        mvc.perform(post("/api/categories").with(csrf()).param("name", " food "))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Category name already exists."));
    }

    @Test
    void invalidCategoryReturnsBadRequest() throws Exception {
        mvc.perform(post("/api/categories").with(csrf()).param("name", "  "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void blankSubcategoryHasFieldValidationError() throws Exception {
        mvc.perform(post("/api/subcategories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"  \",\"categoryId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.subCategoryName").value("Subcategory name is required"));
    }

    @Test
    void validJsonCreatesSubcategory() throws Exception {
        Category category = categories.saveAndFlush(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        mvc.perform(post("/api/subcategories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"Bus\",\"categoryId\":" + category.getCategoryId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subCategoryId").isNumber())
                .andExpect(jsonPath("$.subCategoryName").value("bus"))
                .andExpect(jsonPath("$.categoryId").value(category.getCategoryId()))
                .andExpect(jsonPath("$.categoryName").value("travel"));
        subcategories.flush();
        var saved = subcategories.findAll();
        assertEquals(1, saved.size());
        assertEquals("bus", saved.getFirst().getSubCategoryName());
        assertEquals(category.getCategoryId(), saved.getFirst().getCategory().getCategoryId());
        // Exercise the repository's nested Java property path after renaming categoryId.
        mvc.perform(get("/api/subcategories/by-category/" + category.getCategoryId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].subCategoryName").value("bus"));
    }

    @Test
    void missingParentCategoryReturnsNotFound() throws Exception {
        mvc.perform(post("/api/subcategories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subCategoryName\":\"Bus\",\"categoryId\":2147483647}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedJsonReturnsProblemDetail() throws Exception {
        mvc.perform(post("/api/subcategories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void mismatchedSubcategoryReturnsBadRequest() throws Exception {
        Category food = categories.saveAndFlush(new Category("Food", users.findByEmail("owner@example.com").orElseThrow()));
        Category travel = categories.saveAndFlush(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        SubCategory bus = subcategories.saveAndFlush(new SubCategory("Bus", travel));
        mvc.perform(post("/api/expenses").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":25.50,\"date\":\"2026-12-25\",\"paymentType\":\"CASH\","
                                + "\"categoryId\":" + food.getCategoryId()
                                + ",\"subCategoryId\":" + bus.getSubCategoryId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid expense request"));
        assertEquals(0, expenses.count());
    }

    // Check both optional-subcategory paths through HTTP validation and real persistence.
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createsExpenseSuccessfully(boolean withSubcategory) throws Exception {
        Category category = categories.saveAndFlush(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        Integer subcategoryId = withSubcategory
                ? subcategories.saveAndFlush(new SubCategory("Bus", category)).getSubCategoryId()
                : null;
        var result = mvc.perform(post("/api/expenses").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson("25.50", category.getCategoryId(), subcategoryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.amount").value(25.50))
                .andExpect(jsonPath("$.date").value("2026-12-25"))
                .andExpect(jsonPath("$.description").value("Bus fare"))
                .andExpect(jsonPath("$.paymentType").value("CASH"))
                .andExpect(jsonPath("$.categoryId").value(category.getCategoryId()))
                .andExpect(jsonPath("$.categoryName").value("travel"));
        if (withSubcategory) {
            result.andExpect(jsonPath("$.subCategoryId").value(subcategoryId))
                    .andExpect(jsonPath("$.subCategoryName").value("bus"));
        } else {
            result.andExpect(jsonPath("$.subCategoryId").isEmpty());
        }
        expenses.flush();
        var saved = expenses.findAll();
        assertEquals(1, saved.size());
        assertEquals(0, new BigDecimal("25.50").compareTo(saved.getFirst().getAmount()));
        assertEquals(category.getCategoryId(), saved.getFirst().getCategory().getCategoryId());
        assertEquals(subcategoryId, saved.getFirst().getSubCategory() == null
                ? null : saved.getFirst().getSubCategory().getSubCategoryId());
    }

    // @Positive must reject both zero and negative amounts before any insert occurs.
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.00"})
    void rejectsNonPositiveAmount(String amount) throws Exception {
        Category category = categories.saveAndFlush(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        mvc.perform(post("/api/expenses").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson(amount, category.getCategoryId(), null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("Amount must be a positive number"));
        assertEquals(0, expenses.count());
    }

    @Test
    void updatingMissingExpenseReturnsNotFound() throws Exception {
        Category category = categories.saveAndFlush(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        String json = expenseJson("25.50", category.getCategoryId(), null);
        json = "{\"id\":2147483647," + json.substring(1);
        mvc.perform(put("/api/expenses").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        assertEquals(0, expenses.count());
    }

    private String expenseJson(String amount, Integer categoryId, Integer subcategoryId) {
        return """
                {"amount":%s,"date":"2026-12-25","description":"Bus fare",
                 "paymentType":"CASH","categoryId":%d,"subCategoryId":%s}
                """.formatted(amount, categoryId, subcategoryId);
    }
}
