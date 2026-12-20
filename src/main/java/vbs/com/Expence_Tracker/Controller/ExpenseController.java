package vbs.com.Expence_Tracker.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RestController;
import vbs.com.Expence_Tracker.Dto.ExpenseRequest;
import vbs.com.Expence_Tracker.Dto.ExpenseResponse;
import vbs.com.Expence_Tracker.Service.ExpenseService;

@RestController("/api")
public class ExpenseController {
    @Autowired
    private ExpenseService expenseService;

    public ExpenseResponse createExpense(ExpenseRequest expenseRequest) {
        return expenseService.createExpense(expenseRequest);
    }
}
