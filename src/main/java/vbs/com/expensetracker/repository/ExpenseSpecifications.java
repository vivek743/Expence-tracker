package vbs.com.expensetracker.repository;

import jakarta.persistence.criteria.Predicate;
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

    public static Specification<Expense> matching(LocalDate from, LocalDate to, Integer categoryId,
                                                   PaymentType paymentType, String description) {
        return (root, query, builder) -> {
            var conditions = new ArrayList<Predicate>();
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
