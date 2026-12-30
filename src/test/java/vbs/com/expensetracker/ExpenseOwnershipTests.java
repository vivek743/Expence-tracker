package vbs.com.expensetracker;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.Expense;
import vbs.com.expensetracker.repository.AppUserRepository;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.ExpenseRepository;
import vbs.com.expensetracker.service.ExpenseService;
import vbs.com.expensetracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Use two real database accounts with distinct authenticated identities. These tests check
// that knowing someone else's expense ID never grants read, update, or delete access.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExpenseOwnershipTests {
    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ExpenseRepository expenses;
    @Autowired private ExpenseService service;
    @Autowired private JdbcTemplate jdbc;
    private AppUser alice;
    private AppUser bob;
    private Category food;
    private Expense aliceExpense;
    private Expense bobExpense;

    @BeforeEach
    void seedAccountsAndExpenses() {
        alice = users.save(new AppUser("Alice", "alice@example.com", "unused-test-hash"));
        bob = users.save(new AppUser("Bob", "bob@example.com", "unused-test-hash"));
        food = categories.save(new Category("Food", alice));
        aliceExpense = save(alice, "2026-12-01");
        save(alice, "2026-12-02");
        bobExpense = save(bob, "2026-12-03");
        expenses.flush();
    }

    @Test
    void listAndPaginationTotalsContainOnlyCurrentUsersExpenses() throws Exception {
        mvc.perform(get("/api/expenses").with(user(alice.getEmail())).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].date").value("2026-12-02"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/expenses").with(user(bob.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bobExpense.getId()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void filtersAndForgedOwnerQueryCannotEscapeOwnership() throws Exception {
        mvc.perform(get("/api/expenses").with(user(alice.getEmail()))
                        .param("ownerId", bob.getId().toString()).param("description", "lunch")
                        .param("categoryId", food.getCategoryId().toString())
                        .param("paymentType", "CASH").param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void createUsesSessionIdentityInsteadOfSuppliedOwnerId() throws Exception {
        var result = mvc.perform(post("/api/expenses").with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(requestJson(null, bob.getId())))
                .andExpect(status().isCreated()).andReturn();
        Integer id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertEquals(alice.getId(), expenses.findById(id).orElseThrow().getOwner().getId());
    }

    @Test
    void anotherUsersExpenseCannotBeUpdated() throws Exception {
        mvc.perform(put("/api/expenses").with(user(bob.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(requestJson(aliceExpense.getId(), bob.getId())))
                .andExpect(status().isNotFound());
        assertEquals(0, new BigDecimal("10.00").compareTo(expenses.findById(aliceExpense.getId()).orElseThrow().getAmount()));
    }

    @Test
    void anotherUsersExpenseCannotBeDeleted() throws Exception {
        mvc.perform(delete("/api/expenses/" + aliceExpense.getId()).with(user(bob.getEmail())).with(csrf()))
                .andExpect(status().isNotFound());
        assertTrue(expenses.existsById(aliceExpense.getId()));
    }

    @Test
    void ownerCanUpdateAndDeleteWithoutReassigningOwnership() throws Exception {
        mvc.perform(put("/api/expenses").with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(requestJson(aliceExpense.getId(), bob.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(25.50));
        expenses.flush();
        assertEquals(alice.getId(), expenses.findById(aliceExpense.getId()).orElseThrow().getOwner().getId());
        mvc.perform(delete("/api/expenses/" + aliceExpense.getId()).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNoContent());
        assertFalse(expenses.existsById(aliceExpense.getId()));
    }

    @Test
    void legacyUnassignedExpensesStayHiddenAndCannotBeClaimedThroughApi() throws Exception {
        // Simulate a pre-migration row directly: application constructors require an owner for new rows.
        jdbc.update("INSERT INTO expense (amount, expense_date, payment_type, category_id, owner_id) VALUES (?, ?, ?, ?, NULL)",
                new BigDecimal("99.00"), LocalDate.of(2026, 12, 4), "CASH", food.getCategoryId());
        Integer legacyId = jdbc.queryForObject("SELECT id FROM expense WHERE owner_id IS NULL", Integer.class);
        mvc.perform(get("/api/expenses").with(user(alice.getEmail())))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(delete("/api/expenses/" + legacyId).with(user(alice.getEmail())).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/expenses").with(user(alice.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(requestJson(legacyId, alice.getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void authenticationWithoutAnExistingAccountIsRejected() throws Exception {
        mvc.perform(get("/api/expenses").with(user("deleted@example.com")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void directServiceCallsWithoutAuthenticationCannotReadExpenses() {
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> service.searchExpenses(null, null, null, null, null, 0, 10, "date,desc"));
    }

    private Expense save(AppUser owner, String date) {
        return expenses.save(new Expense(new BigDecimal("10.00"), LocalDate.parse(date), "Lunch",
                PaymentType.CASH, owner.getId().equals(alice.getId()) ? food : categories.save(new Category("Food", bob)), null, owner));
    }

    private String requestJson(Integer id, Long ownerId) {
        String idField = id == null ? "" : "\"id\":" + id + ",";
        return "{" + idField + "\"amount\":25.50,\"date\":\"2026-12-01\",\"paymentType\":\"CASH\","
                + "\"categoryId\":" + food.getCategoryId() + ",\"ownerId\":" + ownerId + "}";
    }
}
