package vbs.com.Expence_Tracker.Controller;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vbs.com.Expence_Tracker.Dto.ExpenseRequest;
import vbs.com.Expence_Tracker.Dto.ExpenseResponse;
import vbs.com.Expence_Tracker.Service.ExpenseService;

import java.util.List;

@RestController("/api")
public class ExpenseController {
    @Autowired
    private ExpenseService expenseService;

    @PostMapping("/expenses")
    public ResponseEntity<ExpenseResponse> createExpense(@Valid @RequestBody ExpenseRequest expenseRequest) {
        return expenseService.createExpense(expenseRequest);
    }

    @GetMapping("/expenses")
    public List<ExpenseResponse> getAllExpenses() {
        return expenseService.getAllExpenses();
    }
}
