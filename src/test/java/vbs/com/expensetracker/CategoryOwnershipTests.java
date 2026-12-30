package vbs.com.expensetracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.entity.*;
import vbs.com.expensetracker.repository.*;
import vbs.com.expensetracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryOwnershipTests {
    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private SubCategoryRepository subcategories;
    @Autowired private ExpenseRepository expenses;
    private AppUser alice;
    private AppUser bob;
    private Category aliceFood;
    private Category bobFood;
    private SubCategory aliceLunch;
    private SubCategory bobLunch;

    @BeforeEach
    void seed() {
        alice = users.save(new AppUser("Alice", "alice@example.com", "unused-test-hash"));
        bob = users.save(new AppUser("Bob", "bob@example.com", "unused-test-hash"));
        // Identical names are valid when owned by different users, including in the database constraint.
        aliceFood = categories.save(new Category("Food", alice));
        bobFood = categories.save(new Category("Food", bob));
        aliceLunch = subcategories.save(new SubCategory("Lunch", aliceFood));
        bobLunch = subcategories.save(new SubCategory("Lunch", bobFood));
        subcategories.flush();
    }

    @Test
    void listsContainOnlyOwnCategoriesAndSubcategories() throws Exception {
        mvc.perform(get("/api/categories").with(user(alice.getEmail())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(aliceFood.getCategoryId()));
        mvc.perform(get("/api/subcategories").with(user(bob.getEmail())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].subCategoryId").value(bobLunch.getSubCategoryId()));
    }

    @Test
    void categoryNamesAreUniqueWithinOneUserButCanRepeatAcrossUsers() throws Exception {
        mvc.perform(post("/api/categories").with(user(alice.getEmail())).with(csrf()).param("name", " food "))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/categories").with(user(alice.getEmail())).with(csrf()).param("name", "Travel"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/categories").with(user(bob.getEmail())).with(csrf()).param("name", "Travel"))
                .andExpect(status().isCreated());
        assertTrue(categories.existsByOwner_IdAndCategoryName(alice.getId(), "travel"));
        assertTrue(categories.existsByOwner_IdAndCategoryName(bob.getId(), "travel"));
    }

    @Test
    void createAndEditPersistLowercaseCategoryNames() throws Exception {
        mvc.perform(post("/api/categories").with(user(alice.getEmail())).with(csrf()).param("name", "  TrAvEl  "))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("travel"));
        categories.flush();
        Category travel = categories.findAllByOwner_Id(alice.getId()).stream()
                .filter(category -> category.getCategoryName().equals("travel")).findFirst().orElseThrow();
        mvc.perform(put("/api/categories/" + travel.getCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .param("name", "  HoLiDaY  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("holiday"));
        categories.flush();
        assertEquals("holiday", categories.findById(travel.getCategoryId()).orElseThrow().getCategoryName());
    }

    @Test
    void foreignCategoryAndSubcategoryReadsEditsAndDeletesAreNotFound() throws Exception {
        String category = "/api/categories/" + bobFood.getCategoryId();
        String subcategory = "/api/subcategories/" + bobLunch.getSubCategoryId();
        mvc.perform(get(category).with(user(alice.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(put(category).with(user(alice.getEmail())).with(csrf()).param("name", "Stolen"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(category).with(user(alice.getEmail())).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get(subcategory).with(user(alice.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(put(subcategory).with(user(alice.getEmail())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(subcategoryJson(aliceFood.getCategoryId()))).andExpect(status().isNotFound());
        mvc.perform(delete(subcategory).with(user(alice.getEmail())).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/subcategories/by-category/" + bobFood.getCategoryId()).with(user(alice.getEmail())))
                .andExpect(status().isNotFound());
        assertTrue(categories.existsById(bobFood.getCategoryId()));
        assertTrue(subcategories.existsById(bobLunch.getSubCategoryId()));
    }

    @Test
    void cannotCreateOrMoveSubcategoryIntoAnotherUsersCategory() throws Exception {
        mvc.perform(post("/api/subcategories").with(user(alice.getEmail())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(subcategoryJson(bobFood.getCategoryId()))).andExpect(status().isNotFound());
        mvc.perform(put("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(subcategoryJson(bobFood.getCategoryId())))
                .andExpect(status().isNotFound());
        assertEquals(aliceFood.getCategoryId(), subcategories.findById(aliceLunch.getSubCategoryId()).orElseThrow()
                .getCategory().getCategoryId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void expenseCannotReferenceAnotherUsersCategoryOrSubcategory(boolean foreignCategory) throws Exception {
        String json = expenseJson(foreignCategory ? bobFood.getCategoryId() : aliceFood.getCategoryId(),
                foreignCategory ? null : bobLunch.getSubCategoryId());
        mvc.perform(post("/api/expenses").with(user(alice.getEmail())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json)).andExpect(status().isNotFound());
        assertEquals(0, expenses.count());
    }

    @Test
    void ownerCanRenameCategoryAndCannotRenameToAnExistingName() throws Exception {
        Category travel = categories.save(new Category("Travel", alice));
        mvc.perform(put("/api/categories/" + travel.getCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .param("name", " food ")).andExpect(status().isConflict());
        mvc.perform(put("/api/categories/" + aliceFood.getCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .param("name", "Groceries")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("groceries"));
        categories.flush();
        assertTrue(categories.existsByOwner_IdAndCategoryName(alice.getId(), "groceries"));
    }

    @Test
    void ownerCanMoveUnusedSubcategoryAndDeleteUnusedRecords() throws Exception {
        Category travel = categories.save(new Category("Travel", alice));
        mvc.perform(put("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(subcategoryJson(travel.getCategoryId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(travel.getCategoryId()));
        mvc.perform(delete("/api/categories/" + aliceFood.getCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/categories/" + travel.getCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());
        assertTrue(categories.existsById(bobFood.getCategoryId()));
    }

    @Test
    void deletingCategoryWithSubcategoriesReturnsConflict() throws Exception {
        mvc.perform(delete("/api/categories/" + aliceFood.getCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        assertTrue(subcategories.existsById(aliceLunch.getSubCategoryId()));
    }

    @Test
    void usedCategoryAndSubcategoryCannotBeDeletedOrMoved() throws Exception {
        expenses.saveAndFlush(new Expense(new BigDecimal("10.00"), LocalDate.of(2026, 12, 1), "Lunch",
                PaymentType.CASH, aliceFood, aliceLunch, alice));
        Category travel = categories.save(new Category("Travel", alice));
        mvc.perform(delete("/api/categories/" + aliceFood.getCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(subcategoryJson(travel.getCategoryId())))
                .andExpect(status().isConflict());
        assertEquals(1, expenses.count());
        // Renaming an in-use subcategory within its existing category remains valid.
        mvc.perform(put("/api/subcategories/" + aliceLunch.getSubCategoryId()).with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(subcategoryJson(aliceFood.getCategoryId())))
                .andExpect(status().isOk());
    }

    @Test
    void inconsistentLegacyExpenseDoesNotExposeAnotherUsersCategoryOrSubcategory() throws Exception {
        expenses.save(new Expense(new BigDecimal("10.00"), LocalDate.of(2026, 12, 1), "Legacy",
                PaymentType.CASH, bobFood, bobLunch, alice));
        expenses.saveAndFlush(new Expense(new BigDecimal("10.00"), LocalDate.of(2026, 12, 1), "Legacy",
                PaymentType.CASH, aliceFood, bobLunch, alice));
        mvc.perform(get("/api/expenses").with(user(alice.getEmail()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private String subcategoryJson(Integer categoryId) {
        return "{\"subCategoryName\":\"Renamed\",\"categoryId\":" + categoryId + "}";
    }

    private String expenseJson(Integer categoryId, Integer subcategoryId) {
        return "{\"amount\":10,\"date\":\"2026-12-01\",\"paymentType\":\"CASH\",\"categoryId\":"
                + categoryId + ",\"subCategoryId\":" + subcategoryId + "}";
    }
}
