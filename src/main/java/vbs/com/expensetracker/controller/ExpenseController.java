package vbs.com.expensetracker.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vbs.com.expensetracker.dto.ExpenseRequest;
import vbs.com.expensetracker.dto.ExpenseResponse;
import vbs.com.expensetracker.service.ExpenseService;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import vbs.com.expensetracker.dto.PageResponse;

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
    public ResponseEntity<PageResponse<ExpenseResponse>> getExpenses(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String paymentType,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "date,desc") String sort) {
        return ResponseEntity.ok(expenseService.searchExpenses(
                from, to, categoryId, paymentType, description, page, size, sort));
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
