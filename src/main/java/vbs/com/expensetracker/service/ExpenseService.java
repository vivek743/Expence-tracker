package vbs.com.expensetracker.service;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.dto.ExpenseRequest;
import vbs.com.expensetracker.dto.ExpenseResponse;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.Expense;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.exception.ResourceNotFoundException;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.ExpenseRepository;
import vbs.com.expensetracker.repository.SubCategoryRepository;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import vbs.com.expensetracker.dto.PageResponse;
import vbs.com.expensetracker.repository.ExpenseSpecifications;
import vbs.com.expensetracker.util.PaymentType;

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

    // One transaction covers loading, relationship validation, saving, and response mapping.
    // A runtime exception rolls back database changes made in this transaction.
    @Transactional
    public ExpenseResponse createExpense(ExpenseRequest request) {
        Category category = findCategory(request.getCategoryId());
        SubCategory subCategory = findSubCategory(request.getSubCategoryId(), category);
        Expense expense = new Expense(request.getAmount(), request.getDate(),
                request.getDescription(), request.getPaymentType(), category, subCategory);
        return toResponse(expenseRepository.save(expense));
    }

    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> searchExpenses(LocalDate from, LocalDate to,
            Integer categoryId, String paymentType, String description, int page, int size, String sort) {
        PaymentType type = validateRequest(from, to, categoryId, paymentType, description);
        PageRequest pagination = pageRequest(page, size, sort);
        var matches = expenseRepository.findAll(
                ExpenseSpecifications.matching(from, to, categoryId, type, description), pagination);
        return PageResponse.from(matches.map(this::toResponse));
    }

    private static @Nullable PaymentType validateRequest(LocalDate from, LocalDate to, Integer categoryId, String paymentType, String description) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must be on or before to.");
        }
        if (categoryId != null && categoryId <= 0) {
            throw new IllegalArgumentException("categoryId must be positive.");
        }
        if (description != null && description.length() > 255) {
            throw new IllegalArgumentException("description must not exceed 255 characters.");
        }
        PaymentType type = null;
        if (paymentType != null) {
            try {
                type = PaymentType.fromString(paymentType);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("paymentType must be ACCOUNT, CASH, or CARD.");
            }
        }
        return type;
    }

    // Validate paging explicitly instead of silently clamping invalid values.
    // A size cap prevents one request from loading an unbounded number of expenses.
    private PageRequest pageRequest(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be >= 0 and size must be between 1 and 100.");
        }

        Map<String, String> fields = Map.of("date", "expenseDate", "amount", "amount", "id", "id",
                "description", "description", "paymentType", "paymentType", "categoryId", "category.categoryId");
        String[] parts = sort.split(",", -1);
        String property = fields.get(parts[0].trim());
        if (parts.length != 2 || property == null
                || !(parts[1].trim().equalsIgnoreCase("asc") || parts[1].trim().equalsIgnoreCase("desc"))) {
            throw new IllegalArgumentException(
                    "sort must be field,asc or field,desc; fields: date, amount, id, description, paymentType, categoryId.");
        }
        Sort.Direction direction = Sort.Direction.valueOf(parts[1].trim().toUpperCase(Locale.ROOT));
        Sort ordering = Sort.by(direction, property);
        // An ID tie-breaker makes equal dates/amounts deterministic across pages.
        if (!property.equals("id")) ordering = ordering.and(Sort.by(Sort.Direction.DESC, "id"));
        return PageRequest.of(page, size, ordering);
    }

    // The loaded expense stays managed for the whole operation. Hibernate detects
    // changes to its fields and writes them when the transaction flushes (dirty checking).
    @Transactional
    public ExpenseResponse updateExpense(ExpenseRequest request) {
        if (request.getId() == null) {
            throw new IllegalArgumentException("Expense ID is required for update.");
        }
        Expense expense = findExpense(request.getId());
        Category category = findCategory(request.getCategoryId());
        SubCategory subCategory = findSubCategory(request.getSubCategoryId(), category);

        // Validate all relationships before changing the managed expense.
        expense.setAmount(request.getAmount());
        expense.setExpenseDate(request.getDate());
        expense.setDescription(request.getDescription());
        expense.setPaymentType(request.getPaymentType());
        expense.setCategory(category);
        expense.setSubCategory(subCategory);

        // An explicit save is unnecessary here because findExpense loaded this entity
        // inside the active transaction. Commit happens after this method returns.
        return toResponse(expense);
    }

    // Load once and delete that entity in the same transaction, instead of checking
    // existence first and asking deleteById to resolve the record again.
    @Transactional
    public void deleteExpense(Integer id) {
        expenseRepository.delete(findExpense(id));
    }

    // Return the required entity itself so validation and saving reuse the same object.
    // Never replace a missing required category with null.
    private Category findCategory(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("Category ID is required.");
        }
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category with ID " + id + " not found."));
    }

    // A missing subcategory ID is allowed. When supplied, load it once, verify its
    // parent category, then reuse that same entity in the expense.
    private SubCategory findSubCategory(Integer id, Category category) {
        if (id == null) {
            return null;
        }
        SubCategory subCategory = subCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subcategory with ID " + id + " not found."));
        if (!category.getCategoryId().equals(subCategory.getCategory().getCategoryId())) {
            throw new IllegalArgumentException("Invalid expense request");
        }
        return subCategory;
    }

    private Expense findExpense(Integer id) {
        return expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense with ID " + id + " not found."));
    }

    // Use one mapper so create, update, and list return the same response fields.
    private ExpenseResponse toResponse(Expense expense) {
        return new ExpenseResponse(
                expense.getId(), expense.getAmount(), expense.getExpenseDate(),
                expense.getDescription(), expense.getPaymentType().toString(),
                expense.getCategory().getCategoryId(), expense.getCategory().getCategoryName(),
                expense.getSubCategory() != null ? expense.getSubCategory().getSubCategoryId() : null,
                expense.getSubCategory() != null ? expense.getSubCategory().getSubCategoryName() : null);
    }
}
