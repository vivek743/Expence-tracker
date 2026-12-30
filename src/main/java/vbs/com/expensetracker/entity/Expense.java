package vbs.com.expensetracker.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.Objects;
import vbs.com.expensetracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "expense")
public class Expense {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;
    @Column(name = "description", length = 255)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", nullable = false)
    private PaymentType paymentType;
    @ManyToOne
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @ManyToOne(optional = true)
    @JoinColumn(name = "subcategory_id")
    private SubCategory subCategory;

    // Nullable only while legacy expenses are awaiting manual assignment. They are invisible
    // to all users. Every new expense must receive an owner through the constructor below.
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", updatable = false)
    private AppUser owner;

    protected Expense() {}

    public Expense(BigDecimal amount, LocalDate expenseDate, String description, PaymentType paymentType, Category category, SubCategory subCategory, AppUser owner) {
        this.owner = Objects.requireNonNull(owner, "New expenses require an owner.");
        this.amount = amount;
        this.expenseDate = expenseDate;
        this.description = description;
        this.paymentType = paymentType;
        this.category = category;
        this.subCategory = subCategory;
    }

    // Ownership cannot be reassigned by ordinary expense updates.
    @JsonIgnore
    public AppUser getOwner() { return owner; }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public PaymentType getPaymentType() {
        return paymentType;
    }

    public void setPaymentType(PaymentType paymentType) {
        this.paymentType = paymentType;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public SubCategory getSubCategory() {
        return subCategory;
    }

    public void setSubCategory(SubCategory subCategory) {
        this.subCategory = subCategory;
    }
}
