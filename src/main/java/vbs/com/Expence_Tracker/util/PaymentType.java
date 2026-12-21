package vbs.com.Expence_Tracker.util;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum PaymentType {
    ACCOUNT,CASH,CARD;

    @JsonCreator
    public static PaymentType fromString(String value) {
        if (value == null) return null;
        return PaymentType.valueOf(value.trim().toUpperCase());
    }
}
