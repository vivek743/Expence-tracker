package vbs.com.expensetracker;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.h2.api.Trigger;
import java.sql.Connection;
import java.sql.SQLException;
import org.springframework.test.web.servlet.MockMvc;
import vbs.com.expensetracker.dto.RegisterRequest;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.exception.DuplicateResourceException;
import vbs.com.expensetracker.repository.*;
import vbs.com.expensetracker.service.AppUserService;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// No test-level transaction: verify committed defaults and rollback of a real registration failure.
// A separate in-memory database keeps these cleanup operations independent of the other API fixtures.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:registration_defaults")
@AutoConfigureMockMvc
class RegistrationDefaultsTests {
    @Autowired private MockMvc mvc;
    @Autowired private AppUserService service;
    @Autowired private AppUserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ExpenseRepository expenses;
    @Autowired private SubCategoryRepository subcategories;
    @Autowired private JdbcTemplate jdbc;

    @AfterEach
    void cleanup() {
        jdbc.execute("DROP TRIGGER IF EXISTS fail_starter");
        expenses.deleteAll();
        subcategories.deleteAll();
        categories.deleteAll();
        users.deleteAll();
    }

    @Test
    void registrationCreatesPrivateStarterTreeWithoutSampleExpenses() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice\",\"email\":\"alice@example.com\",\"password\":\"Learning-Java-123!\"}"))
                .andExpect(status().isCreated());
        Long ownerId = users.findByEmail("alice@example.com").orElseThrow().getId();
        var owned = categories.findAllByOwner_Id(ownerId);
        assertEquals(Set.of("food", "transport", "bills", "shopping"),
                owned.stream().map(category -> category.getCategoryName()).collect(Collectors.toSet()));
        Map<String, Set<String>> tree = subcategories.findAllByCategory_Owner_Id(ownerId).stream()
                .collect(Collectors.groupingBy(sub -> sub.getCategory().getCategoryName(),
                        Collectors.mapping(SubCategory::getSubCategoryName, Collectors.toSet())));
        assertEquals(Map.of("food", Set.of("breakfast", "lunch", "dinner"),
                "transport", Set.of("public transport", "fuel"),
                "bills", Set.of("electricity", "internet"),
                "shopping", Set.of("groceries", "clothing")), tree);
        assertEquals(0, expenses.count());
        mvc.perform(get("/api/categories").with(user("alice@example.com")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void defaultsAreSeparateEditableAndStayDeletedAfterLogin() throws Exception {
        Long alice = service.register(request("alice@example.com")).id();
        Long bob = service.register(request("bob@example.com")).id();
        var aliceFood = categories.findAllByOwner_Id(alice).stream()
                .filter(category -> category.getCategoryName().equals("food")).findFirst().orElseThrow();
        var bobFood = categories.findAllByOwner_Id(bob).stream()
                .filter(category -> category.getCategoryName().equals("food")).findFirst().orElseThrow();
        assertNotEquals(aliceFood.getCategoryId(), bobFood.getCategoryId());
        mvc.perform(put("/api/categories/" + aliceFood.getCategoryId()).with(user("alice@example.com")).with(csrf())
                        .param("name", "meals")).andExpect(status().isOk());
        var subs = subcategories.findAllByCategory_CategoryIdAndCategory_Owner_Id(aliceFood.getCategoryId(), alice);
        mvc.perform(put("/api/subcategories/" + subs.getFirst().getSubCategoryId()).with(user("alice@example.com")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subCategoryName\":\"brunch\",\"categoryId\":"
                                + aliceFood.getCategoryId() + "}"))
                .andExpect(status().isOk());
        for (var sub : subs) {
            mvc.perform(delete("/api/subcategories/" + sub.getSubCategoryId()).with(user("alice@example.com")).with(csrf()))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(delete("/api/categories/" + aliceFood.getCategoryId()).with(user("alice@example.com")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@example.com\",\"password\":\"Learning-Java-123!\"}"))
                .andExpect(status().isOk());
        assertEquals(3, categories.findAllByOwner_Id(alice).size());
        assertEquals(4, categories.findAllByOwner_Id(bob).size());
        assertEquals("food", categories.findById(bobFood.getCategoryId()).orElseThrow().getCategoryName());
        assertEquals(9, subcategories.findAllByCategory_Owner_Id(bob).size());
    }

    @Test
    void duplicateRegistrationDoesNotAddExtraDefaults() {
        service.register(request("alice@example.com"));
        assertThrows(DuplicateResourceException.class, () -> service.register(request("alice@example.com")));
        assertEquals(1, users.count());
        assertEquals(4, categories.count());
        assertEquals(9, subcategories.count());
    }

    @Test
    void failureWhileCreatingDefaultsRollsBackTheWholeRegistration() {
        // The account and first category have already been saved when the first subcategory fails.
        jdbc.execute("CREATE TRIGGER fail_starter BEFORE INSERT ON subcategory FOR EACH ROW CALL '"
                + FailStarterTrigger.class.getName() + "'");
        assertThrows(DataAccessException.class, () -> service.register(request("alice@example.com")));
        assertEquals(0, users.count());
        assertEquals(0, categories.count());
        assertEquals(0, subcategories.count());
    }

    // A test-only database trigger produces a real insert failure without mocking persistence.
    public static class FailStarterTrigger implements Trigger {
        @Override
        public void fire(Connection connection, Object[] oldRow, Object[] newRow) throws SQLException {
            throw new SQLException("Simulated starter insert failure", "45000");
        }
    }

    private RegisterRequest request(String email) {
        return new RegisterRequest("Learner", email, "Learning-Java-123!");
    }
}
