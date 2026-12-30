package vbs.com.expensetracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.entity.*;
import vbs.com.expensetracker.repository.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SubCategoryUniquenessTests {
    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private SubCategoryRepository subcategories;
    private Category food;
    private Category travel;
    private Category bobFood;
    private SubCategory lunch;

    @BeforeEach
    void seed() {
        AppUser alice = users.save(new AppUser("Alice", "alice@example.com", "unused-test-hash"));
        AppUser bob = users.save(new AppUser("Bob", "bob@example.com", "unused-test-hash"));
        food = categories.save(new Category("Food", alice));
        travel = categories.save(new Category("Travel", alice));
        bobFood = categories.save(new Category("Food", bob));
        lunch = subcategories.saveAndFlush(new SubCategory("Lunch", food));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Lunch", "lunch", "  LUNCH  "})
    void duplicateCreateIsConflictIgnoringCaseAndSpaces(String name) throws Exception {
        mvc.perform(post("/api/subcategories").with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(name, food.getCategoryId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Subcategory name already exists in this category."));
        assertEquals(1, subcategories.count());
    }

    @Test
    void sameNameIsAllowedInOtherCategoriesAndOtherAccounts() throws Exception {
        mvc.perform(post("/api/subcategories").with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("Lunch", travel.getCategoryId())))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.subCategoryName").value("lunch"));
        mvc.perform(post("/api/subcategories").with(user("bob@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("Lunch", bobFood.getCategoryId())))
                .andExpect(status().isCreated());
        assertEquals(3, subcategories.count());
    }

    @Test
    void savingOwnUnchangedNameSucceeds() throws Exception {
        mvc.perform(put("/api/subcategories/" + lunch.getSubCategoryId()).with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(" LUNCH ", food.getCategoryId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subCategoryName").value("lunch"));
    }

    @Test
    void renameAndMoveCannotCreateDuplicates() throws Exception {
        SubCategory dinner = subcategories.save(new SubCategory("Dinner", food));
        subcategories.saveAndFlush(new SubCategory("Lunch", travel));
        mvc.perform(put("/api/subcategories/" + dinner.getSubCategoryId()).with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("lunch", food.getCategoryId())))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/subcategories/" + lunch.getSubCategoryId()).with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json("lunch", travel.getCategoryId())))
                .andExpect(status().isConflict());
        assertEquals("dinner", subcategories.findById(dinner.getSubCategoryId()).orElseThrow().getSubCategoryName());
        assertEquals(food.getCategoryId(), subcategories.findById(lunch.getSubCategoryId()).orElseThrow().getCategory().getCategoryId());
    }

    @Test
    void databaseRejectsDuplicatesEvenIfServiceCheckIsBypassed() {
        // The database constraint is the final guard when concurrent requests both pass the pre-check.
        assertThrows(DataIntegrityViolationException.class,
                () -> subcategories.saveAndFlush(new SubCategory(" LUNCH ", food)));
    }

    private String json(String name, Integer categoryId) {
        return "{\"subCategoryName\":\"" + name + "\",\"categoryId\":" + categoryId + "}";
    }
}
