package vbs.com.Expence_Tracker.Service;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import vbs.com.Expence_Tracker.Dto.ExpenseRequest;
import vbs.com.Expence_Tracker.Dto.ExpenseResponse;
import vbs.com.Expence_Tracker.Entity.Expense;
import vbs.com.Expence_Tracker.Repository.CategoryRepository;
import vbs.com.Expence_Tracker.Repository.ExpenseRepository;
import vbs.com.Expence_Tracker.Repository.SubCategoryRepository;

import java.util.List;

@Service
public class ExpenseService {
    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final SubCategoryRepository subCategoryRepository;

    public ExpenseService(ExpenseRepository expenseRepository, CategoryRepository categoryRepository, SubCategoryRepository subCategoryRepository) {
        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
        this.subCategoryRepository = subCategoryRepository;
    }


    public ResponseEntity<ExpenseResponse> createExpense(ExpenseRequest expenseRequest) {
        if(isValidExpenseRequest(expenseRequest)) {
            Expense expense = new Expense(
                    expenseRequest.getAmount(),
                    expenseRequest.getDate(),
                    expenseRequest.getDescription(),
                    expenseRequest.getPaymentType(),
                    categoryRepository.findById(expenseRequest.getCategoryId()).orElse(null),
                    expenseRequest.getSubCategoryId() != null ? subCategoryRepository.findById(expenseRequest.getSubCategoryId()).orElse(null) : null
            );
            expenseRepository.save(expense);
            ExpenseResponse response = new ExpenseResponse(
                    expense.getId(),
                    expense.getAmount(),
                    expense.getExpenseDate(),
                    expense.getDescription(),
                    expense.getPaymentType().toString(),
                    expense.getCategory() != null ? expense.getCategory().getCategory_id() : null,
                    expense.getCategory() != null ? expense.getCategory().getCategoryName() : null,
                    expense.getSubCategory() != null ? expense.getSubCategory().getSubCategory_id() : null,
                    expense.getSubCategory() != null ? expense.getSubCategory().getSubCategoryName() : null
            );
            return ResponseEntity.ok(response);
        } else {
            throw new IllegalArgumentException("Invalid expense request");
        }
    }

    private boolean isValidExpenseRequest(ExpenseRequest expenseRequest) {
        Integer categoryId = expenseRequest.getCategoryId();
        if (categoryId == null || !categoryRepository.existsById(categoryId)) {
            return false;
        }

        Integer subCategoryId = expenseRequest.getSubCategoryId();
        if (subCategoryId != null) {
            return subCategoryRepository.findById(subCategoryId)
                    .map(subCategory -> categoryId.equals(subCategory.getCategory().getCategory_id()))
                    .orElse(false); // Returns false if subcategory doesn't exist
        }

        return true;
    }

    public List<ExpenseResponse> getAllExpenses() {
        return expenseRepository.findAll().stream()
                .map(expense -> new ExpenseResponse(
                        expense.getId(),
                        expense.getAmount(),
                        expense.getExpenseDate(),
                        expense.getDescription(),
                        expense.getPaymentType().toString(),
                        expense.getCategory() != null ? expense.getCategory().getCategory_id() : null,
                        expense.getCategory() != null ? expense.getCategory().getCategoryName() : null,
                        expense.getSubCategory() != null ? expense.getSubCategory().getSubCategory_id() : null,
                        expense.getSubCategory() != null ? expense.getSubCategory().getSubCategoryName() : null
                ))
                .toList();
    }
}
