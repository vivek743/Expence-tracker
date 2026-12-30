package vbs.com.expensetracker.repository;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;
import vbs.com.expensetracker.entity.Expense;
import vbs.com.expensetracker.util.PaymentType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Locale;

// Specifications build database WHERE conditions from whichever optional filters were supplied.
// Unlike filtering a Java list, this lets the database filter BEFORE selecting a page.
public final class ExpenseSpecifications {
    private ExpenseSpecifications() {}

    public static Specification<Expense> matching(Long ownerId, LocalDate from, LocalDate to, Integer categoryId,
                                                   PaymentType paymentType, String description) {
        return (root, query, builder) -> {
            var conditions = new ArrayList<Predicate>();
            // Ownership is mandatory and combined with every optional filter. This also scopes
            // totalElements/totalPages and excludes unassigned legacy rows before pagination.
            conditions.add(builder.equal(root.get("owner").get("id"), ownerId));
            // Legacy assignments must agree: never expose a category owned by another account.
            conditions.add(builder.equal(root.get("category").get("owner").get("id"), ownerId));
            // Hide inconsistent legacy links rather than showing another user's subcategory name.
            var subcategory = root.join("subCategory", JoinType.LEFT);
            conditions.add(builder.or(builder.isNull(root.get("subCategory")),
                    builder.equal(subcategory.get("category").get("categoryId"), root.get("category").get("categoryId"))));
            if (from != null) conditions.add(builder.greaterThanOrEqualTo(root.get("expenseDate"), from));
            if (to != null) conditions.add(builder.lessThanOrEqualTo(root.get("expenseDate"), to));
            if (categoryId != null) conditions.add(builder.equal(root.get("category").get("categoryId"), categoryId));
            if (paymentType != null) conditions.add(builder.equal(root.get("paymentType"), paymentType));
            if (description != null && !description.isBlank()) {
                String text = description.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_");
                conditions.add(builder.like(builder.lower(root.get("description")), "%" + text + "%", '!'));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }
}
