package vbs.com.Expence_Tracker.Dto;

import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import vbs.com.Expence_Tracker.util.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

public class ExpenseRequest {
    private Integer id;
    @NotNull(message = "Amount is required")
    @Digits(integer = 10, fraction = 2, message = "Amount must be a valid number with up to 10 digits and 2 decimal places")
    @Positive(message = "Amount must be a positive number")
    private BigDecimal amount;
    @NotNull(message = "Date is required")
    private LocalDate date;
    @Size(max = 255, message = "Description must not exceed 255 characters")
    private String description;
    @NotNull(message = "Payment type is required")
    private PaymentType paymentType;
    @NotNull(message = "Category ID is required")
    private Integer categoryId;
    private Integer subCategoryId;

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

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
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

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public Integer getSubCategoryId() {
        return subCategoryId;
    }

    public void setSubCategoryId(Integer subCategoryId) {
        this.subCategoryId = subCategoryId;
    }
}
