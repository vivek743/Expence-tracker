package vbs.com.Expence_Tracker.Service;

import org.springframework.stereotype.Service;
import vbs.com.Expence_Tracker.Dto.ExpenseRequest;
import vbs.com.Expence_Tracker.Dto.ExpenseResponse;
import vbs.com.Expence_Tracker.Repository.CategoryRepository;
import vbs.com.Expence_Tracker.Repository.ExpenseRepository;
import vbs.com.Expence_Tracker.Repository.SubCategoryRepository;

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


    public ExpenseResponse createExpense(ExpenseRequest expenseRequest) {

    }
}
