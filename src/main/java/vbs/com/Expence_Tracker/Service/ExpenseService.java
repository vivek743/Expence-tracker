package vbs.com.Expence_Tracker.Service;

import jakarta.validation.Valid;
import vbs.com.Expence_Tracker.Exception.ResourceNotFoundException;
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


    // Services return data; controllers decide the successful HTTP response.
    public ExpenseResponse createExpense(ExpenseRequest expenseRequest) {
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
            return response;
        } else {
            throw new IllegalArgumentException("Invalid expense request");
        }
    }

    private boolean isValidExpenseRequest(ExpenseRequest expenseRequest) {
        Integer categoryId = expenseRequest.getCategoryId();
        if (categoryId == null) {
            return false;
        }
        // Distinguish missing references (404) from a category/subcategory mismatch (400).
        if (!categoryRepository.existsById(categoryId)) {
            throw new ResourceNotFoundException("Category with ID " + categoryId + " not found.");
        }

        Integer subCategoryId = expenseRequest.getSubCategoryId();
        if (subCategoryId != null) {
            return subCategoryRepository.findById(subCategoryId)
                    .map(subCategory -> categoryId.equals(subCategory.getCategory().getCategory_id()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Subcategory with ID " + subCategoryId + " not found."));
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

    public ExpenseResponse updateExpense(@Valid ExpenseRequest expenseRequest) {
        if (expenseRequest.getId() == null) {
            throw new IllegalArgumentException("Expense ID is required for update.");
        }

        return expenseRepository.findById(expenseRequest.getId())
                .map(existingExpense -> {
                    if (!isValidExpenseRequest(expenseRequest)) {
                        throw new IllegalArgumentException("Invalid expense request");
                    }

                    existingExpense.setAmount(expenseRequest.getAmount());
                    existingExpense.setExpenseDate(expenseRequest.getDate());
                    existingExpense.setDescription(expenseRequest.getDescription());
                    existingExpense.setPaymentType(expenseRequest.getPaymentType());
                    existingExpense.setCategory(categoryRepository.findById(expenseRequest.getCategoryId()).orElse(null));
                    existingExpense.setSubCategory(expenseRequest.getSubCategoryId() != null ? subCategoryRepository.findById(expenseRequest.getSubCategoryId()).orElse(null) : null);

                    expenseRepository.save(existingExpense);

                    ExpenseResponse response = new ExpenseResponse(
                            existingExpense.getId(),
                            existingExpense.getAmount(),
                            existingExpense.getExpenseDate(),
                            existingExpense.getDescription(),
                            existingExpense.getPaymentType().toString(),
                            existingExpense.getCategory() != null ? existingExpense.getCategory().getCategory_id() : null,
                            existingExpense.getCategory() != null ? existingExpense.getCategory().getCategoryName() : null,
                            existingExpense.getSubCategory() != null ? existingExpense.getSubCategory().getSubCategory_id() : null,
                            existingExpense.getSubCategory() != null ? existingExpense.getSubCategory().getSubCategoryName() : null
                    );

                    return response;
                })
                .orElseThrow(() -> new ResourceNotFoundException("Expense with ID " + expenseRequest.getId() + " not found."));
    }

    public void deleteExpense(Integer id) {
        if (!expenseRepository.existsById(id)) {
            throw new ResourceNotFoundException("Expense with ID " + id + " not found.");
        }
        expenseRepository.deleteById(id);
    }
}
