package vbs.com.Expence_Tracker.Controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vbs.com.Expence_Tracker.Dto.ExpenseRequest;
import vbs.com.Expence_Tracker.Dto.ExpenseResponse;
import vbs.com.Expence_Tracker.Service.ExpenseService;

import java.util.List;

// @RequestMapping sets the URL prefix; @RestController identifies a REST controller.
@RestController
@RequestMapping("/api")
public class ExpenseController {
    // Constructor injection makes the required dependency explicit.
    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    // HTTP status and headers belong in the controller, while the service returns the DTO.
    @PostMapping("/expenses")
    public ResponseEntity<ExpenseResponse> createExpense(@Valid @RequestBody ExpenseRequest expenseRequest) {
        return ResponseEntity.status(201).body(expenseService.createExpense(expenseRequest));
    }

    @GetMapping("/expenses")
    public ResponseEntity<List<ExpenseResponse>> getAllExpenses() {
        return ResponseEntity.ok(expenseService.getAllExpenses());
    }

    @PutMapping("/expenses")
    public ResponseEntity<ExpenseResponse> updateExpense(@Valid @RequestBody ExpenseRequest expenseRequest) {
        return ResponseEntity.ok(expenseService.updateExpense(expenseRequest));
    }

    @DeleteMapping("/expenses/{id}")
    public ResponseEntity<Void> deleteExpense(@PathVariable Integer id) {
        expenseService.deleteExpense(id);
        return ResponseEntity.noContent().build();
    }
}
