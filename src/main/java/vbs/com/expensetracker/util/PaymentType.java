package vbs.com.expensetracker.util;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Locale;

public enum PaymentType {
    ACCOUNT,CASH,CARD;

    @JsonCreator
    public static PaymentType fromString(String value) {
        if (value == null) return null;
        return PaymentType.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
