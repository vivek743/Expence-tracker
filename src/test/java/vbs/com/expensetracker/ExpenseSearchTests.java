package vbs.com.expensetracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.repository.AppUserRepository;
import org.springframework.security.test.context.support.WithMockUser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.Expense;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.ExpenseRepository;
import vbs.com.expensetracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// HTTP tests exercise parameter binding, validation, SQL filters, sorting, and page metadata.
// Rollback isolates the fixtures for each test, including parameterized invocations.
@SpringBootTest
@AutoConfigureMockMvc
// Existing API behavior is tested as an authenticated caller; auth itself has separate tests.
@WithMockUser(username = "owner@example.com")
@Transactional
class ExpenseSearchTests {
    @Autowired private AppUserRepository users;
    @Autowired private MockMvc mvc;
    @Autowired private CategoryRepository categories;
    @Autowired private ExpenseRepository expenses;
    private AppUser owner;
    private Category food;
    private Expense latest;
    private Expense tied;

    @BeforeEach
    void seedExpenses() {
        owner = users.save(new AppUser("Owner", "owner@example.com", "unused-test-hash"));
        food = categories.save(new Category("Food", users.findByEmail("owner@example.com").orElseThrow()));
        Category travel = categories.save(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        save(food, "2026-11-30", "5.00", PaymentType.CASH, "Old lunch");
        save(food, "2026-12-01", "10.00", PaymentType.CASH, "Lunch at cafe");
        save(travel, "2026-12-15", "20.00", PaymentType.CARD, "Train ticket");
        save(food, "2026-12-31", "30.00", PaymentType.CASH, "LUNCH with friends");
        latest = save(travel, "2027-01-01", "40.00", PaymentType.ACCOUNT, null);
        tied = save(food, "2027-01-01", "50.00", PaymentType.CARD, "Discount 10%_!");
        expenses.flush();
    }

    @Test
    void defaultsToFirstPageNewestFirstWithIdTieBreaker() throws Exception {
        mvc.perform(get("/api/expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content.length()").value(6))
                .andExpect(jsonPath("$.content[0].id").value(tied.getId()))
                .andExpect(jsonPath("$.content[1].id").value(latest.getId()));
    }

    @Test
    void combinesFiltersAndIncludesBothDateBoundaries() throws Exception {
        mvc.perform(get("/api/expenses").param("from", "2026-12-01").param("to", "2026-12-31")
                        .param("categoryId", food.getCategoryId().toString())
                        .param("paymentType", "cash").param("description", "  lunch  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].date").value("2026-12-31"))
                .andExpect(jsonPath("$.content[1].date").value("2026-12-01"));
    }

    @ParameterizedTest
    @CsvSource({"from,2027-01-01,2", "to,2026-12-01,2", "paymentType,CARD,2",
                "description,LUNCH,3", "description,10%_!,1", "description,no-match,0"})
    void appliesEachOptionalFilterIndependently(String parameter, String value, int matches) throws Exception {
        mvc.perform(get("/api/expenses").param(parameter, value))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(matches))
                .andExpect(jsonPath("$.content.length()").value(matches));
    }

    @Test
    void filtersByCategoryAlone() throws Exception {
        mvc.perform(get("/api/expenses").param("categoryId", food.getCategoryId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test
    void returnsSecondPageWithTotalsAndCustomSort() throws Exception {
        mvc.perform(get("/api/expenses").param("page", "1").param("size", "2").param("sort", "amount,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].amount").value(20.00))
                .andExpect(jsonPath("$.content[1].amount").value(30.00));
    }

    @Test
    void paginatesFilteredResultsAndSortsDatesAscending() throws Exception {
        mvc.perform(get("/api/expenses").param("description", "lunch").param("sort", "date,asc")
                        .param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].date").value("2026-12-01"));
    }

    @Test
    void pageBeyondLastIsEmptyButRetainsTotal() throws Exception {
        mvc.perform(get("/api/expenses").param("page", "10").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @ParameterizedTest
    @CsvSource({"page,-1", "size,0", "size,101", "size,abc", "categoryId,0", "categoryId,abc",
                "paymentType,BITCOIN", "from,not-a-date", "sort,unknown", "sort,'amount,sideways'",
                "sort,'category.password,asc'", "sort,'amount,asc,extra'"})
    void invalidParametersReturnBadRequest(String parameter, String value) throws Exception {
        mvc.perform(get("/api/expenses").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void reversedDateRangeReturnsBadRequest() throws Exception {
        mvc.perform(get("/api/expenses").param("from", "2026-12-31").param("to", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("from must be on or before to."));
    }

    private Expense save(Category category, String date, String amount, PaymentType type, String description) {
        return expenses.save(new Expense(new BigDecimal(amount), LocalDate.parse(date), description,
                type, category, null, owner));
    }
}
