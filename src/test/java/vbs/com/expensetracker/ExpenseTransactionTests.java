package vbs.com.expensetracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vbs.com.expensetracker.dto.ExpenseRequest;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.exception.ResourceNotFoundException;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.ExpenseRepository;
import vbs.com.expensetracker.repository.SubCategoryRepository;
import vbs.com.expensetracker.service.ExpenseService;
import vbs.com.expensetracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// No test-level transaction: assertions read committed results after the service returns.
@SpringBootTest
@WithMockUser(username = "owner@example.com")
class ExpenseTransactionTests {
    @Autowired private AppUserRepository users;
    @Autowired private ExpenseService service;
    @Autowired private ExpenseRepository expenses;
    @Autowired private CategoryRepository categories;
    @Autowired private SubCategoryRepository subcategories;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void seedUser() {
        resetDatabase();
        users.save(new AppUser("Owner", "owner@example.com", "unused-test-hash"));
    }

    @AfterEach
    void resetDatabase() {
        expenses.deleteAll();
        subcategories.deleteAll();
        categories.deleteAll();
        users.deleteAll();
    }

    @Test
    void updatePersistsThroughDirtyCheckingAndCanClearSubcategory() {
        Category category = categories.save(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        SubCategory subCategory = subcategories.save(new SubCategory("Bus", category));
        ExpenseRequest request = request(category.getCategoryId());
        request.setSubCategoryId(subCategory.getSubCategoryId());
        Integer id = service.createExpense(request).getId();
        request.setId(id);
        request.setSubCategoryId(null);
        request.setAmount(new BigDecimal("80.25"));
        service.updateExpense(request);

        var saved = expenses.findById(id).orElseThrow();
        assertEquals(0, new BigDecimal("80.25").compareTo(saved.getAmount()));
        assertNull(saved.getSubCategory());
        service.deleteExpense(id);
        assertFalse(expenses.existsById(id));
    }

    @Test
    void mismatchedUpdateLeavesExistingExpenseUnchanged() {
        Category food = categories.save(new Category("Food", users.findByEmail("owner@example.com").orElseThrow()));
        Category travel = categories.save(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        SubCategory bus = subcategories.save(new SubCategory("Bus", travel));
        ExpenseRequest request = request(food.getCategoryId());
        Integer id = service.createExpense(request).getId();
        request.setId(id);
        request.setAmount(new BigDecimal("999.00"));
        request.setSubCategoryId(bus.getSubCategoryId());

        assertThrows(IllegalArgumentException.class, () -> service.updateExpense(request));
        assertEquals(0, new BigDecimal("25.50").compareTo(expenses.findById(id).orElseThrow().getAmount()));
    }

    @Test
    void serviceJoinsCallerTransactionAndInsertRollsBackOnFailure() {
        Category category = categories.save(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            service.createExpense(request(category.getCategoryId()));
            assertEquals(1, expenses.count());
            throw new IllegalStateException("Simulate a later failure in the same transaction");
        }));
        assertEquals(0, expenses.count());
    }

    @Test
    void missingRelatedRecordsDoNotCreateAnExpense() {
        assertThrows(ResourceNotFoundException.class,
                () -> service.createExpense(request(Integer.MAX_VALUE)));
        Category category = categories.save(new Category("Travel", users.findByEmail("owner@example.com").orElseThrow()));
        ExpenseRequest request = request(category.getCategoryId());
        request.setSubCategoryId(Integer.MAX_VALUE);
        assertThrows(ResourceNotFoundException.class, () -> service.createExpense(request));
        assertEquals(0, expenses.count());
    }

    private ExpenseRequest request(Integer categoryId) {
        ExpenseRequest request = new ExpenseRequest();
        request.setCategoryId(categoryId);
        request.setAmount(new BigDecimal("25.50"));
        request.setDate(LocalDate.of(2026, 12, 25));
        request.setPaymentType(PaymentType.CASH);
        return request;
    }
}
